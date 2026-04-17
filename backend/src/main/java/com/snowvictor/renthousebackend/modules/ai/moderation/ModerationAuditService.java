package com.snowvictor.renthousebackend.modules.ai.moderation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;

/**
 * 审核命中异步落库。
 * <p>
 * 原始内容仅保存 SHA-256 哈希与前 256 字符截断样本，避免敏感词原文在审计表二次扩散。
 * 写库失败不影响主链路（仅告警）。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModerationAuditService {

    private final AiModerationLogMapper mapper;

    @Async
    public void record(Long userId, String sessionId, String content,
                       ModerationResult result, CheckScene scene) {
        try {
            AiModerationLog entity = AiModerationLog.builder()
                    .userId(userId)
                    .sessionId(sessionId)
                    .scene(scene.name())
                    .ruleType(result.getRuleType())
                    .hitWords(result.getHitWords() == null ? null : String.join(",", result.getHitWords()))
                    .contentHash(sha256(content))
                    .contentSample(sample(content))
                    .action("BLOCK")
                    .createTime(LocalDateTime.now())
                    .build();
            mapper.insert(entity);
        } catch (Exception e) {
            log.warn("Record moderation log failed, scene={}, ruleType={}", scene, result.getRuleType(), e);
        }
    }

    private static String sha256(String text) {
        if (text == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    private static String sample(String text) {
        if (text == null) return null;
        return text.length() <= 256 ? text : text.substring(0, 256);
    }
}
