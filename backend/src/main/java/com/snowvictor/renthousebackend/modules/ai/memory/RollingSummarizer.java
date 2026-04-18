package com.snowvictor.renthousebackend.modules.ai.memory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 对话记忆滚动压缩器。
 * <p>
 * 触发条件（{@link MemoryCompactionProperties}）：
 * <ul>
 *   <li>USER+ASSISTANT 消息数 &gt; {@code compactTriggerSize}</li>
 *   <li>未持有压缩锁（Redis SETNX，30s TTL）</li>
 * </ul>
 * 流程：读取最老 {@code compactBatchSize} 条 → 调 LLM 生成段落摘要 →
 * 与已有摘要拼接写入 {@code AI_CHAT_SUMMARY} → LTRIM 原 List 移除已压缩条目。
 * <br>
 * 所有错误被吞掉并记 {@code log.warn}，绝不影响主对话流式响应。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class RollingSummarizer {

    private static final Duration SUMMARY_TTL = Duration.ofDays(7);
    private static final Duration LOCK_TTL = Duration.ofSeconds(30);
    private static final String SUMMARY_SYSTEM_PROMPT =
            "你是对话摘要助手。请用 100 字以内中文，提炼下列对话的关键事实、需求、偏好与未完结事项。" +
                    "不要寒暄、不要夸饰，只保留后续对话可能依赖的信息。";

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final ChatModel chatModel;
    private final MemoryCompactionProperties properties;

    /**
     * 入口：在 add() 后可被调用。异步、幂等、失败静默。
     */
    @Async
    public void maybeCompactAsync(String conversationId) {
        if (!properties.isCompactionEnabled() || conversationId == null || conversationId.isEmpty()) {
            return;
        }
        try {
            compact(conversationId);
        } catch (Exception e) {
            log.warn("RollingSummarizer.compact failed, conversationId={}", conversationId, e);
        }
    }

    void compact(String conversationId) {
        String memoryKey = RedisKeyConstants.AI_CHAT_MEMORY + conversationId;
        Long size = stringRedisTemplate.opsForList().size(memoryKey);
        if (size == null || size <= properties.getCompactTriggerSize()) {
            return;
        }

        String lockKey = RedisKeyConstants.AI_CHAT_SUMMARY_LOCK + conversationId;
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, "1", LOCK_TTL);
        if (!Boolean.TRUE.equals(acquired)) {
            log.debug("RollingSummarizer.compact skipped (lock busy), conversationId={}", conversationId);
            return;
        }

        try {
            int toCompact = Math.min(properties.getCompactBatchSize(),
                    Math.max(0, size.intValue() - properties.getKeepRecent()));
            if (toCompact <= 0) {
                return;
            }
            List<String> oldest = stringRedisTemplate.opsForList().range(memoryKey, 0, toCompact - 1);
            if (oldest == null || oldest.isEmpty()) {
                return;
            }

            String oldestText = renderMessagesForPrompt(oldest);
            if (oldestText.isBlank()) {
                // 整段是 METADATA 或解析失败，不消耗模型 tokens
                stringRedisTemplate.opsForList().trim(memoryKey, toCompact, -1);
                return;
            }

            String summary = callSummaryModel(oldestText);
            if (summary == null || summary.isBlank()) {
                log.warn("RollingSummarizer got empty summary, conversationId={}", conversationId);
                return;
            }

            String summaryKey = RedisKeyConstants.AI_CHAT_SUMMARY + conversationId;
            String existing = stringRedisTemplate.opsForValue().get(summaryKey);
            String merged = existing == null || existing.isBlank()
                    ? summary
                    : existing + "\n\n---\n\n" + summary;
            stringRedisTemplate.opsForValue().set(summaryKey, merged, SUMMARY_TTL);

            stringRedisTemplate.opsForList().trim(memoryKey, toCompact, -1);
            log.info("ai.memory.compact conversationId={} compacted={} kept={}",
                    conversationId, toCompact, size - toCompact);
        } finally {
            stringRedisTemplate.delete(lockKey);
        }
    }

    private String callSummaryModel(String text) {
        Prompt prompt = new Prompt(List.of(
                new SystemMessage(SUMMARY_SYSTEM_PROMPT),
                new UserMessage(text)
        ));
        ChatResponse response = chatModel.call(prompt);
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return null;
        }
        String out = response.getResult().getOutput().getText();
        return out == null ? null : out.trim();
    }

    /**
     * 将 List 中原始 JSON 消息拼装成适合送给摘要模型的文本，跳过 METADATA。
     */
    private String renderMessagesForPrompt(List<String> rawJsonMessages) {
        StringBuilder sb = new StringBuilder();
        List<String> lines = new ArrayList<>(rawJsonMessages.size());
        for (String json : rawJsonMessages) {
            try {
                Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
                String type = String.valueOf(map.getOrDefault("type", ""));
                if ("METADATA".equals(type)) continue;
                String content = String.valueOf(map.getOrDefault("content", ""));
                if (content.isBlank()) continue;
                lines.add(roleLabel(type) + "：" + content);
            } catch (JsonProcessingException e) {
                // 跳过坏数据
            }
        }
        for (String line : lines) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private static String roleLabel(String type) {
        return switch (type) {
            case "USER" -> "用户";
            case "ASSISTANT" -> "助手";
            case "SYSTEM" -> "系统";
            default -> type;
        };
    }
}
