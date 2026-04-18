package com.snowvictor.renthousebackend.modules.ai.memory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.modules.ai.dto.AiMessagePersistDTO;
import com.snowvictor.renthousebackend.modules.ai.publisher.AiMessageArchivePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 基于 Redis List 的 ChatMemory 实现
 * <p>
 * 供 Spring AI {@link org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor} 使用，
 * 通过 Redis List 结构存储对话历史，支持滚动窗口裁剪和自动过期。
 * </p>
 *
 * <b>Redis 数据结构：</b>
 * <pre>
 * Key:   rent:ai:chat:memory:{conversationId}
 * Type:  List（每条元素为 JSON: {"type":"USER","content":"..."}）
 * TTL:   7 天（每次写入刷新）
 * </pre>
 *
 * @Author: MoYuan
 * @Date: 2026/2/25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisChatMemory implements ChatMemory {

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final AiMessageArchivePublisher aiMessageArchivePublisher;
    /**
     * 可选注入：仅在 AI 启用时存在。关闭 AI 或精简环境下为空，不触发压缩。
     */
    private final ObjectProvider<RollingSummarizer> rollingSummarizerProvider;

    /** Redis Key 过期时间，每次对话都会刷新 TTL，保证活跃会话不会过期 */
    private static final Duration TTL = Duration.ofDays(7);

    /** Redis List 最大长度（硬限制），防止上下文无限增长导致 BigKey / Token 爆炸 */
    private static final int MAX_LIST_SIZE = 50;

    /**
     * 追加消息到对话记忆
     * <p>
     * Redis 操作流程：
     * 1. 遍历消息列表，逐条序列化为 JSON 并 RPUSH 到 List 尾部
     * 2. LTRIM 滚动窗口裁剪，只保留最近 MAX_LIST_SIZE 条
     * 3. EXPIRE 刷新 TTL，保证活跃会话不过期
     * </p>
     *
     * @param conversationId 会话唯一标识
     * @param messages       待追加的消息列表
     */
    @Override
    public void add(String conversationId, List<Message> messages) {
        String key = RedisKeyConstants.AI_CHAT_MEMORY + conversationId;
        for (Message message : messages) {
            try {
                // 序列化为简单 JSON，附带时间戳和稳定消息 UID，便于前端历史回放
                long timestamp = System.currentTimeMillis();
                String messageUid = UUID.randomUUID().toString();
                Map<String, Object> map = new LinkedHashMap<>(4);
                map.put("type", message.getMessageType().name());
                map.put("content", message.getText());
                map.put("timestamp", timestamp);
                map.put("messageUid", messageUid);
                String json = objectMapper.writeValueAsString(map);
                stringRedisTemplate.opsForList().rightPush(key, json);
                // ---- 新增：异步落库 ----
                String[] parts = conversationId.split(":", 2);
                if (parts.length == 2) {
                    Long userId = Long.valueOf(parts[0]);
                    String sessionId = parts[1];
                    AiMessagePersistDTO dto = AiMessagePersistDTO.builder()
                            .userId(userId)
                            .sessionId(sessionId)
                            .messageUid(messageUid)
                            .role(message.getMessageType().name())
                            .contentType("text")
                            .content(message.getText())
                            .build();
                    aiMessageArchivePublisher.publish(dto);
                }
            } catch (JsonProcessingException e) {
                log.error("AI ChatMemory 序列化失败, conversationId={}", conversationId, e);
            }catch (Exception e) {
                log.warn("发送AI消息落库MQ失败(不影响对话)", e);
            }
        }
        // 滚动窗口裁剪：只保留最近 N 条，避免 BigKey
        stringRedisTemplate.opsForList().trim(key, -MAX_LIST_SIZE, -1);
        // 刷新 TTL：活跃会话续命
        stringRedisTemplate.expire(key, TTL);
        // 异步触发摘要压缩（可选；AI 关闭时 Provider 为空）
        RollingSummarizer summarizer = rollingSummarizerProvider.getIfAvailable();
        if (summarizer != null) {
            try {
                summarizer.maybeCompactAsync(conversationId);
            } catch (Exception e) {
                log.debug("trigger RollingSummarizer failed, conversationId={}", conversationId, e);
            }
        }
    }

    /**
     * 获取对话历史（最多返回 MAX_LIST_SIZE 条）
     * <p>
     * ChatMemory 在 Spring AI 1.1.x 中接口为 get(conversationId)，
     * 这里保持与内部滚动窗口一致，仅返回最近 MAX_LIST_SIZE 条。
     * 单条反序列化失败时跳过，不影响整体会话。
     * 类型为 METADATA 的条目（如房源卡片元数据）不属于对话消息，自动跳过。
     * </p>
     */
    @Override
    @SuppressWarnings("unchecked")
    public List<Message> get(String conversationId) {
        String key = RedisKeyConstants.AI_CHAT_MEMORY + conversationId;
        // 计算起始位置，取最后 MAX_LIST_SIZE 条
        long len = Optional.ofNullable(stringRedisTemplate.opsForList().size(key)).orElse(0L);
        long start = Math.max(0, len - MAX_LIST_SIZE);
        List<String> raw = stringRedisTemplate.opsForList().range(key, start, -1);
        List<Message> recent = raw == null || raw.isEmpty()
                ? List.of()
                : raw.stream()
                        .map(json -> {
                            try {
                                Map<String, String> map = objectMapper.readValue(json, Map.class);
                                String type = map.get("type");
                                // 跳过 METADATA 条目（房源卡片等元数据，不参与对话上下文）
                                if ("METADATA".equals(type)) return null;
                                String content = map.get("content");
                                return toMessage(type, content);
                            } catch (JsonProcessingException e) {
                                log.warn("AI ChatMemory 反序列化失败(跳过), conversationId={}", conversationId);
                                return null;
                            }
                        })
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());

        // 前置 Rolling Summary（如存在），用 SystemMessage 形式注入上下文
        String summary = loadSummary(conversationId);
        if (summary != null && !summary.isBlank()) {
            List<Message> result = new ArrayList<>(recent.size() + 1);
            result.add(new SystemMessage("以下是历史对话摘要，用于补充上下文：\n" + summary));
            result.addAll(recent);
            return result;
        }
        return recent;
    }

    private String loadSummary(String conversationId) {
        try {
            return stringRedisTemplate.opsForValue()
                    .get(RedisKeyConstants.AI_CHAT_SUMMARY + conversationId);
        } catch (Exception e) {
            log.debug("load summary failed, conversationId={}", conversationId, e);
            return null;
        }
    }

    /**
     * 追加元数据到对话记忆（如房源卡片）。
     * <p>
     * 元数据以 type=METADATA 存储在 List 中，
     * {@link #get(String)} 读取时会自动跳过，不参与 Spring AI 的上下文窗口。
     * 仅供前端加载历史消息时还原结构化数据。
     * </p>
     *
     * @param conversationId 会话唯一标识
     * @param contentType    元数据类型（如 "house_cards"）
     * @param data           元数据内容
     */
    public void addMetadata(String conversationId, String contentType, Object data) {
        String key = RedisKeyConstants.AI_CHAT_MEMORY + conversationId;
        try {
            Map<String, Object> meta = new java.util.LinkedHashMap<>();
            meta.put("type", "METADATA");
            meta.put("contentType", contentType);
            meta.put("data", data);
            String json = objectMapper.writeValueAsString(meta);
            stringRedisTemplate.opsForList().rightPush(key, json);
            stringRedisTemplate.expire(key, TTL);
        } catch (JsonProcessingException e) {
            log.error("AI ChatMemory 元数据序列化失败, conversationId={}", conversationId, e);
        }
    }

    /**
     * 清空指定会话的对话记忆
     *
     * @param conversationId 会话唯一标识
     */
    @Override
    public void clear(String conversationId) {
        stringRedisTemplate.delete(RedisKeyConstants.AI_CHAT_MEMORY + conversationId);
        // 同步清理长期摘要，避免残留
        stringRedisTemplate.delete(RedisKeyConstants.AI_CHAT_SUMMARY + conversationId);
    }

    /**
     * 将 MessageType 字符串 + 文本内容还原为 Spring AI Message 对象
     */
    private Message toMessage(String type, String content) {
        if (type == null) return new UserMessage(content);
        return switch (MessageType.valueOf(type)) {
            case USER -> new UserMessage(content);
            case ASSISTANT -> new AssistantMessage(content);
            case SYSTEM -> new SystemMessage(content);
            default -> new UserMessage(content);
        };
    }
}
