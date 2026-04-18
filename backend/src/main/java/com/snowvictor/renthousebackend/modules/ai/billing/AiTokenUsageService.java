package com.snowvictor.renthousebackend.modules.ai.billing;

import com.snowvictor.renthousebackend.modules.ai.ratelimit.AiRateLimitAspect;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * AI Token 计量服务：
 * <ul>
 *   <li>Redis 端累加当日用量供限流前置校验（{@link AiRateLimitAspect}）</li>
 *   <li>异步落库 {@code ai_token_usage}，用于对账与长期分析</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiTokenUsageService {

    private final StringRedisTemplate stringRedisTemplate;
    private final AiTokenUsageMapper mapper;

    /**
     * 记录一次模型调用的 Token 消耗。<br>
     * 若任一参数不可用（null 或负数）则记为 0，避免 NPE 影响主流程。
     */
    @Async
    public void record(Long userId, String sessionId, String model,
                       Integer inputTokens, Integer outputTokens) {
        int in = safeInt(inputTokens);
        int out = safeInt(outputTokens);
        int total = in + out;
        try {
            // 1. Redis 当日累加（供限流前置校验）
            if (userId != null && total > 0) {
                String key = AiRateLimitAspect.tokenKey(userId);
                Long newVal = stringRedisTemplate.opsForValue().increment(key, total);
                if (newVal != null && newVal == total) {
                    stringRedisTemplate.expire(key, AiRateLimitAspect.tokenKeyTtl());
                }
            }
            // 2. 异步落库
            AiTokenUsage entity = AiTokenUsage.builder()
                    .userId(userId)
                    .sessionId(sessionId)
                    .model(model)
                    .inputTokens(in)
                    .outputTokens(out)
                    .totalTokens(total)
                    .costCents(0)
                    .createTime(LocalDateTime.now())
                    .build();
            mapper.insert(entity);
        } catch (Exception e) {
            log.warn("Record ai token usage failed, userId={}, model={}", userId, model, e);
        }
    }

    private static int safeInt(Integer v) {
        return v == null || v < 0 ? 0 : v;
    }
}
