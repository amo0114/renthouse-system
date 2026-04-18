package com.snowvictor.renthousebackend.modules.ai.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.modules.ai.dto.AiSessionUpsertDTO;
import com.snowvictor.renthousebackend.modules.ai.memory.SessionTitleGenerator;
import com.snowvictor.renthousebackend.modules.ai.publisher.AiSessionArchivePublisher;
import com.snowvictor.renthousebackend.modules.ai.service.AiSessionService;
import com.snowvictor.renthousebackend.modules.ai.vo.AiMessageItemVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiMessagePageVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionCreateVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionItemVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionListVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiSessionServiceImpl implements AiSessionService {

    private static final Duration SESSION_TTL = Duration.ofDays(30);
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int DEFAULT_MSG_PAGE_SIZE = 20;
    private static final int MAX_MSG_PAGE_SIZE = 100;

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final AiSessionArchivePublisher aiSessionArchivePublisher;
    /**
     * 可选依赖：AI 启用时才存在；关闭 AI 的精简部署不触发。
     */
    private final ObjectProvider<SessionTitleGenerator> titleGeneratorProvider;

    /**
     * 创建新会话并初始化 Redis 元信息与索引。
     */
    @Override
    public AiSessionCreateVO createSession(Long userId) {
        String sessionId = "ai_" + System.currentTimeMillis() + "_" + ThreadLocalRandom.current().nextInt(1000, 9999);
        long now = System.currentTimeMillis();
        String title = "新会话";
        initSessionMeta(userId, sessionId, title, now);
        return AiSessionCreateVO.builder()
                .sessionId(sessionId)
                .title(title)
                .createdAt(now)
                .build();
    }

    /**
     * 会话列表分页（按 lastActiveAt 倒序）。
     * Redis ZSet 使用 offset + limit 读取，再关联 Hash 元信息。
     */
    @Override
    public AiSessionListVO listSessions(Long userId, Integer page, Integer size) {
        int pageNo = (page == null || page < 1) ? 1 : page;
        int pageSize = normalizeSize(size, DEFAULT_PAGE_SIZE, MAX_PAGE_SIZE);
        long start = (long) (pageNo - 1) * pageSize;
        long end = start + pageSize - 1;

        String indexKey = sessionIndexKey(userId);
        Set<ZSetOperations.TypedTuple<String>> tuples = stringRedisTemplate.opsForZSet()
                .reverseRangeWithScores(indexKey, start, end);
        // 兼容历史数据：若只存在 memory key 而无 session 索引，先尝试自动回填再读取
        if (tuples == null || tuples.isEmpty()) {
            tryBackfillSessionIndexFromMemory(userId);
            tuples = stringRedisTemplate.opsForZSet().reverseRangeWithScores(indexKey, start, end);
        }
        if (tuples == null || tuples.isEmpty()) {
            return AiSessionListVO.builder()
                    .list(List.of())
                    .hasMore(Boolean.FALSE)
                    .build();
        }

        List<AiSessionItemVO> list = tuples.stream()
                .map(tuple -> buildSessionItem(userId, tuple.getValue(), tuple.getScore()))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Long total = stringRedisTemplate.opsForZSet().size(indexKey);
        boolean hasMore = total != null && (start + list.size() < total);
        return AiSessionListVO.builder().list(list).hasMore(hasMore).build();
    }

    /**
     * 历史消息分页。
     * 消息来源于 ChatMemory Redis List，按页从尾部回读（最新消息在后）。
     */
    @Override
    public AiMessagePageVO pageMessages(Long userId, String sessionId, Integer page, Integer size) {
        requireSessionId(sessionId);
        int pageNo = (page == null || page < 1) ? 1 : page;
        int pageSize = normalizeSize(size, DEFAULT_MSG_PAGE_SIZE, MAX_MSG_PAGE_SIZE);

        String memoryKey = memoryKey(userId, sessionId);
        long total = Optional.ofNullable(stringRedisTemplate.opsForList().size(memoryKey)).orElse(0L);
        if (total <= 0) {
            return AiMessagePageVO.builder().list(List.of()).hasMore(Boolean.FALSE).build();
        }

        long from = Math.max(0, total - (long) pageNo * pageSize);
        long to = total - (long) (pageNo - 1) * pageSize - 1;
        if (from > to) {
            return AiMessagePageVO.builder().list(List.of()).hasMore(Boolean.FALSE).build();
        }

        List<String> raw = stringRedisTemplate.opsForList().range(memoryKey, from, to);
        List<AiMessageItemVO> list = parseMessages(raw);
        return AiMessagePageVO.builder()
                .list(list)
                .hasMore(from > 0)
                .build();
    }

    /**
     * 更新会话标题（仅元信息）。
     */
    @Override
    public void updateTitle(Long userId, String sessionId, String title) {
        requireSessionId(sessionId);
        String key = sessionKey(userId, sessionId);
        if (Boolean.FALSE.equals(stringRedisTemplate.hasKey(key))) {
            throw new BusinessException(ResultCode.BAD_REQUEST.getCode(), "会话不存在");
        }
        stringRedisTemplate.opsForHash().put(key, "title", title);
        stringRedisTemplate.expire(key, SESSION_TTL);
        try {
            AiSessionUpsertDTO dto = AiSessionUpsertDTO.builder()
                    .userId(userId)
                    .sessionId(sessionId)
                    .title(title)
                    .lastActiveAt(LocalDateTime.now())
                    .deleted(false)
                    .build();
            aiSessionArchivePublisher.publish(dto);
        } catch (Exception e) {
            log.warn("发送AI会话标题更新MQ失败", e);
        }
    }

    /**
     * 软删除会话。
     * 1) 从索引中移除，列表不再展示
     * 2) 元信息打 deleted=1
     */
    @Override
    public void deleteSession(Long userId, String sessionId) {
        requireSessionId(sessionId);
        String key = sessionKey(userId, sessionId);
        String indexKey = sessionIndexKey(userId);
        stringRedisTemplate.opsForHash().put(key, "deleted", "1");
        stringRedisTemplate.opsForZSet().remove(indexKey, sessionId);
        stringRedisTemplate.expire(key, SESSION_TTL);
        try {
            AiSessionUpsertDTO dto = AiSessionUpsertDTO.builder()
                    .userId(userId)
                    .sessionId(sessionId)
                    .deleted(true)
                    .lastActiveAt(LocalDateTime.now())
                    .build();
            aiSessionArchivePublisher.publish(dto);
        } catch (Exception e) {
            log.warn("发送AI会话删除MQ失败", e);
        }
    }

    /**
     * 对话完成后触达会话元信息：
     * - 刷新活跃时间
     * - 更新预览文本
     * - 同步消息条数
     * - 刷新 ZSet 排序
     */
    @Override
    public void touchSession(Long userId, String sessionId, String question, String answer) {
        if (!StringUtils.hasText(sessionId) || userId == null) {
            return;
        }
        long now = System.currentTimeMillis();
        String key = sessionKey(userId, sessionId);
        String indexKey = sessionIndexKey(userId);

        String title = (String) stringRedisTemplate.opsForHash().get(key, "title");
        if (!StringUtils.hasText(title)) {
            title = buildTitle(question);
            initSessionMeta(userId, sessionId, title, now);
        } else if ("新会话".equals(title)) {
            // 首条消息时用问题内容替换默认标题
            title = buildTitle(question);
            stringRedisTemplate.opsForHash().put(key, "title", title);
        }

        stringRedisTemplate.opsForHash().put(key, "lastActiveAt", String.valueOf(now));
        stringRedisTemplate.opsForHash().put(key, "lastPreview", shorten(StringUtils.hasText(answer) ? answer : question, 120));
        stringRedisTemplate.opsForHash().put(key, "deleted", "0");
        Long msgCount = Optional.ofNullable(stringRedisTemplate.opsForList().size(memoryKey(userId, sessionId))).orElse(0L);
        stringRedisTemplate.opsForHash().put(key, "msgCount", String.valueOf(msgCount));
        stringRedisTemplate.expire(key, SESSION_TTL);
        stringRedisTemplate.opsForZSet().add(indexKey, sessionId, now);
        stringRedisTemplate.expire(indexKey, SESSION_TTL);
        // 异步让 LLM 生成更精炼的标题（仅在默认标题且消息量达到阈值时触发）
        SessionTitleGenerator generator = titleGeneratorProvider.getIfAvailable();
        if (generator != null) {
            try {
                generator.maybeGenerateAsync(userId, sessionId);
            } catch (Exception e) {
                log.debug("trigger title generator failed, userId={} sessionId={}", userId, sessionId, e);
            }
        }
        // ---- 新增：异步落库 ----
        try {
            AiSessionUpsertDTO dto = AiSessionUpsertDTO.builder()
                    .userId(userId)
                    .sessionId(sessionId)
                    .title(title)
                    .lastPreview(shorten(answer, 120))
                    .msgCount(msgCount.intValue())
                    .lastActiveAt(LocalDateTime.now())
                    .deleted(false)
                    .build();
            aiSessionArchivePublisher.publish(dto);
        } catch (Exception e) {
            log.warn("发送AI会话落库MQ失败(不影响对话)", e);
        }
    }

    /**
     * 将索引中的 sessionId 关联到会话元信息，组装为列表项。
     */
    private AiSessionItemVO buildSessionItem(Long userId, String sessionId, Double score) {
        if (!StringUtils.hasText(sessionId)) {
            return null;
        }
        String key = sessionKey(userId, sessionId);
        Map<Object, Object> map = stringRedisTemplate.opsForHash().entries(key);
        if (map == null || map.isEmpty()) {
            return null;
        }
        String deleted = stringValue(map.get("deleted"));
        if ("1".equals(deleted)) {
            return null;
        }
        String title = stringValue(map.get("title"));
        String preview = stringValue(map.get("lastPreview"));
        Long lastActiveAt = parseLong(stringValue(map.get("lastActiveAt")));
        if (lastActiveAt == null && score != null) {
            lastActiveAt = score.longValue();
        }
        Long msgCount = parseLong(stringValue(map.get("msgCount")));
        if (msgCount == null) {
            msgCount = Optional.ofNullable(stringRedisTemplate.opsForList().size(memoryKey(userId, sessionId))).orElse(0L);
        }
        return AiSessionItemVO.builder()
                .sessionId(sessionId)
                .title(StringUtils.hasText(title) ? title : "新会话")
                .lastPreview(preview)
                .lastActiveAt(lastActiveAt)
                .msgCount(msgCount)
                .build();
    }

    /**
     * 初始化会话元信息并写入索引。
     */
    private void initSessionMeta(Long userId, String sessionId, String title, long now) {
        String key = sessionKey(userId, sessionId);
        String indexKey = sessionIndexKey(userId);
        Map<String, String> meta = new HashMap<>();
        meta.put("title", title);
        meta.put("createdAt", String.valueOf(now));
        meta.put("lastActiveAt", String.valueOf(now));
        meta.put("lastPreview", "");
        meta.put("msgCount", "0");
        meta.put("deleted", "0");
        stringRedisTemplate.opsForHash().putAll(key, meta);
        stringRedisTemplate.expire(key, SESSION_TTL);
        stringRedisTemplate.opsForZSet().add(indexKey, sessionId, now);
        stringRedisTemplate.expire(indexKey, SESSION_TTL);
    }

    /**
     * 反序列化 Redis List 中的消息 JSON，转为前端可用的 role/content/cards。
     * METADATA 类型的条目（如 house_cards）会挂载到前一条 AI 消息上，不单独展示。
     */
    @SuppressWarnings("unchecked")
    private List<AiMessageItemVO> parseMessages(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<AiMessageItemVO> list = new ArrayList<>(raw.size());
        int index = 0;
        for (String json : raw) {
            try {
                Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
                String type = String.valueOf(map.getOrDefault("type", "USER"));

                // 元数据条目：将卡片数据挂载到前一条 AI 消息
                if ("METADATA".equals(type)) {
                    String contentType = String.valueOf(map.get("contentType"));
                    if ("house_cards".equals(contentType) && !list.isEmpty()) {
                        AiMessageItemVO lastMsg = list.get(list.size() - 1);
                        if ("assistant".equals(lastMsg.getRole())) {
                            Object data = map.get("data");
                            if (data instanceof List) {
                                lastMsg.setCards((List<Map<String, Object>>) data);
                            }
                        }
                    }
                    continue;
                }

                String content = String.valueOf(map.getOrDefault("content", ""));
                Long timestamp = parseLongFromMap(map, "timestamp");
                String messageUid = parseStringFromMap(map, "messageUid");
                String role = roleByType(type);
                String stableSuffix = StringUtils.hasText(messageUid)
                        ? messageUid
                        : (timestamp != null ? String.valueOf(timestamp) : Integer.toUnsignedString(json.hashCode()));
                String id = role + "_" + index + "_" + stableSuffix;

                list.add(AiMessageItemVO.builder()
                        .id(id)
                        .role(role)
                        .content(content)
                        .createdAt(timestamp)
                        .build());
                index++;
            } catch (JsonProcessingException e) {
                log.warn("parse ai message failed, raw={}", json);
            }
        }
        return list;
    }

    private String parseStringFromMap(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) return null;
        String text = String.valueOf(val);
        return StringUtils.hasText(text) ? text : null;
    }

    private Long parseLongFromMap(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null) return null;
        if (val instanceof Number) return ((Number) val).longValue();
        try {
            return Long.parseLong(String.valueOf(val));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String roleByType(String type) {
        return switch (type) {
            case "ASSISTANT" -> "assistant";
            case "SYSTEM" -> "system";
            default -> "user";
        };
    }

    private int normalizeSize(Integer size, int defaultSize, int maxSize) {
        int v = (size == null || size < 1) ? defaultSize : size;
        return Math.min(v, maxSize);
    }

    private String buildTitle(String question) {
        if (!StringUtils.hasText(question)) {
            return "新会话";
        }
        return shorten(question, 20);
    }

    private String shorten(String text, int maxLen) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        String t = text.trim();
        return t.length() > maxLen ? t.substring(0, maxLen) : t;
    }

    private void requireSessionId(String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST.getCode(), "sessionId不能为空");
        }
    }

    private String sessionKey(Long userId, String sessionId) {
        return RedisKeyConstants.AI_CHAT_SESSION + userId + ":" + sessionId;
    }

    private String sessionIndexKey(Long userId) {
        return RedisKeyConstants.AI_CHAT_SESSION_INDEX + userId;
    }

    private String memoryKey(Long userId, String sessionId) {
        return RedisKeyConstants.AI_CHAT_MEMORY + userId + ":" + sessionId;
    }

    /**
     * 从 memory key 反向构建 session 索引（迁移兜底）。
     * 适用场景：旧版本只写了 ChatMemory，没有写 session index/meta。
     * 使用 SCAN 安全迭代，避免 keys() 阻塞 Redis。
     */
    private void tryBackfillSessionIndexFromMemory(Long userId) {
        String prefix = RedisKeyConstants.AI_CHAT_MEMORY + userId + ":";
        Set<String> memoryKeys = new HashSet<>();

        // 使用 SCAN 安全迭代，避免 keys() 阻塞 Redis
        try (var cursor = stringRedisTemplate.scan(org.springframework.data.redis.core.ScanOptions.scanOptions()
                .match(prefix + "*")
                .count(100)
                .build())) {
            cursor.forEachRemaining(memoryKeys::add);
        }

        if (memoryKeys.isEmpty()) {
            return;
        }
        String indexKey = sessionIndexKey(userId);
        long now = System.currentTimeMillis();
        int repaired = 0;

        for (String memoryKey : memoryKeys) {
            if (!StringUtils.hasText(memoryKey) || !memoryKey.startsWith(prefix)) {
                continue;
            }
            String sessionId = memoryKey.substring(prefix.length());
            if (!StringUtils.hasText(sessionId)) {
                continue;
            }
            String sessionKey = sessionKey(userId, sessionId);
            if (Boolean.FALSE.equals(stringRedisTemplate.hasKey(sessionKey))) {
                String preview = extractLastPreview(memoryKey);
                Long msgCount = Optional.ofNullable(stringRedisTemplate.opsForList().size(memoryKey)).orElse(0L);
                Map<String, String> meta = new HashMap<>();
                meta.put("title", buildTitle(preview));
                meta.put("createdAt", String.valueOf(now));
                meta.put("lastActiveAt", String.valueOf(now));
                meta.put("lastPreview", preview);
                meta.put("msgCount", String.valueOf(msgCount));
                meta.put("deleted", "0");
                stringRedisTemplate.opsForHash().putAll(sessionKey, meta);
                stringRedisTemplate.expire(sessionKey, SESSION_TTL);
                repaired++;
            }
            stringRedisTemplate.opsForZSet().add(indexKey, sessionId, now);
        }
        stringRedisTemplate.expire(indexKey, SESSION_TTL);
        if (repaired > 0) {
            log.info("AI session index backfilled from memory, userId={}, repaired={}", userId, repaired);
        }
    }

    private String extractLastPreview(String memoryKey) {
        String lastJson = stringRedisTemplate.opsForList().index(memoryKey, -1);
        if (!StringUtils.hasText(lastJson)) {
            return "";
        }
        try {
            Map<String, String> map = objectMapper.readValue(lastJson, new TypeReference<>() {});
            return shorten(map.getOrDefault("content", ""), 120);
        } catch (JsonProcessingException e) {
            return "";
        }
    }

    private Long parseLong(String v) {
        if (!StringUtils.hasText(v)) {
            return null;
        }
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String stringValue(Object obj) {
        return obj == null ? null : String.valueOf(obj);
    }
}
