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
import java.util.List;
import java.util.Map;

/**
 * 会话标题生成器。
 * <p>
 * 规则：
 * <ul>
 *   <li>当会话消息数到达 {@code titleTriggerSize}（默认 6，即前 3 轮）且仍是默认标题 "新会话" 时触发</li>
 *   <li>取最近 N 条真实对话送入小模型，生成 ≤ {@code titleMaxLength} 字的精炼标题</li>
 *   <li>失败时静默回退到首问截断，不阻塞主流程</li>
 * </ul>
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class SessionTitleGenerator {

    private static final Duration LOCK_TTL = Duration.ofSeconds(30);
    private static final Duration SESSION_TTL = Duration.ofDays(30);
    private static final String DEFAULT_TITLE = "新会话";

    private static final String TITLE_PROMPT_TEMPLATE =
            "你是会话标题助手。请根据以下对话，为其生成一个不超过 %d 个汉字的中文标题。" +
                    "只输出标题正文，不要加书名号、引号或说明文字。";

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final ChatModel chatModel;
    private final MemoryCompactionProperties properties;

    @Async
    public void maybeGenerateAsync(Long userId, String sessionId) {
        if (!properties.isTitleEnabled() || userId == null || sessionId == null || sessionId.isEmpty()) {
            return;
        }
        try {
            generate(userId, sessionId);
        } catch (Exception e) {
            log.warn("SessionTitleGenerator failed, userId={}, sessionId={}", userId, sessionId, e);
        }
    }

    void generate(Long userId, String sessionId) {
        String sessionKey = RedisKeyConstants.AI_CHAT_SESSION + userId + ":" + sessionId;
        if (Boolean.FALSE.equals(stringRedisTemplate.hasKey(sessionKey))) {
            return;
        }
        Object currentTitle = stringRedisTemplate.opsForHash().get(sessionKey, "title");
        if (currentTitle != null && !DEFAULT_TITLE.equals(currentTitle.toString())
                && !currentTitle.toString().isBlank()) {
            // 已有自定义标题（用户手动改名或已经生成过），不重复生成
            return;
        }

        String memoryKey = RedisKeyConstants.AI_CHAT_MEMORY + userId + ":" + sessionId;
        Long size = stringRedisTemplate.opsForList().size(memoryKey);
        if (size == null || size < properties.getTitleTriggerSize()) {
            return;
        }

        String lockKey = RedisKeyConstants.AI_CHAT_TITLE_LOCK + userId + ":" + sessionId;
        Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, "1", LOCK_TTL);
        if (!Boolean.TRUE.equals(acquired)) {
            return;
        }

        try {
            int firstN = Math.min(properties.getTitleTriggerSize(), size.intValue());
            List<String> rawMessages = stringRedisTemplate.opsForList().range(memoryKey, 0, firstN - 1);
            if (rawMessages == null || rawMessages.isEmpty()) {
                return;
            }
            String rendered = renderMessages(rawMessages);
            if (rendered.isBlank()) {
                return;
            }

            String title = callTitleModel(rendered);
            if (title == null || title.isBlank()) {
                return;
            }
            String normalized = normalize(title, properties.getTitleMaxLength());
            if (normalized.isBlank()) {
                return;
            }

            stringRedisTemplate.opsForHash().put(sessionKey, "title", normalized);
            stringRedisTemplate.expire(sessionKey, SESSION_TTL);
            log.info("ai.session.title.generated userId={} sessionId={} title={}",
                    userId, sessionId, normalized);
        } finally {
            stringRedisTemplate.delete(lockKey);
        }
    }

    private String callTitleModel(String dialogue) {
        String systemText = String.format(TITLE_PROMPT_TEMPLATE, properties.getTitleMaxLength());
        Prompt prompt = new Prompt(List.of(
                new SystemMessage(systemText),
                new UserMessage(dialogue)
        ));
        ChatResponse response = chatModel.call(prompt);
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return null;
        }
        String out = response.getResult().getOutput().getText();
        return out == null ? null : out.trim();
    }

    private String renderMessages(List<String> rawJsonMessages) {
        StringBuilder sb = new StringBuilder();
        for (String json : rawJsonMessages) {
            try {
                Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
                String type = String.valueOf(map.getOrDefault("type", ""));
                if ("METADATA".equals(type)) continue;
                String content = String.valueOf(map.getOrDefault("content", ""));
                if (content.isBlank()) continue;
                sb.append(roleLabel(type)).append("：").append(content).append('\n');
            } catch (JsonProcessingException ignored) {
                // skip
            }
        }
        return sb.toString();
    }

    /**
     * 去掉引号/书名号，限长截断。
     */
    static String normalize(String raw, int maxLen) {
        String t = raw.replaceAll("[\\s\\r\\n\\t]+", "").trim();
        t = t.replaceAll("^[\"“”'《<]+", "").replaceAll("[\"“”'》>]+$", "");
        if (t.length() > maxLen) {
            t = t.substring(0, maxLen);
        }
        return t;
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
