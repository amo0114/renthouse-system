package com.snowvictor.renthousebackend.modules.ai.tools.confirm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * AI 写操作二次确认 Token 服务。
 * <p>
 * 流程：
 * <ol>
 *   <li>Tool 以 dry-run 模式执行，验证参数后调用 {@link #issue(Long, String, Map)} 生成 token</li>
 *   <li>前端弹窗展示 params，用户点击确认</li>
 *   <li>前端重发带 {@code confirmToken} 的请求，Tool 调用 {@link #consume(Long, String)} 校验并取回参数</li>
 *   <li>参数一致后调用真实服务执行</li>
 * </ol>
 * <p>
 * 存储：Redis String，key={@link RedisKeyConstants#AI_CONFIRM_TOKEN}+{userId}:{token}，
 * TTL 5 分钟；consume 采用「GET+DEL」两步一次性消费，防止 token 被重放。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConfirmTokenService {

    private static final Duration TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 生成并存储 token。
     *
     * @param userId 发起用户
     * @param action 动作名，用于还原时区分（如 {@code createAppointment}）
     * @param params 用户确认的参数快照（会被完整写回，避免 LLM 改参）
     * @return 16 位十六进制 token
     */
    public String issue(Long userId, String action, Map<String, Object> params) {
        if (userId == null || action == null || action.isEmpty()) {
            throw new IllegalArgumentException("issue requires non-null userId and action");
        }
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        long now = System.currentTimeMillis();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("action", action);
        payload.put("userId", userId);
        payload.put("params", params == null ? Map.of() : params);
        payload.put("createdAt", now);
        try {
            String json = objectMapper.writeValueAsString(payload);
            stringRedisTemplate.opsForValue().set(key(userId, token), json, TTL);
        } catch (Exception e) {
            log.warn("ConfirmTokenService.issue serialize failed, action={}", action, e);
            throw new IllegalStateException("failed to persist confirm token", e);
        }
        return token;
    }

    /**
     * 消费 token；成功返回 {@link PendingAction}，失败（不存在/已过期/跨用户）返回 {@code null}。
     * <p>
     * 注意：即便 consume 失败也不会删除其他用户的 token；因为 key 已经按 userId 分片。
     */
    public PendingAction consume(Long userId, String token) {
        if (userId == null || token == null || token.isEmpty()) return null;
        String redisKey = key(userId, token);
        String json = stringRedisTemplate.opsForValue().get(redisKey);
        if (json == null || json.isEmpty()) {
            return null;
        }
        // 幂等消费：无论解析是否成功，先删 key
        stringRedisTemplate.delete(redisKey);
        try {
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
            String action = String.valueOf(map.get("action"));
            Object issuedForObj = map.get("userId");
            Long issuedFor = issuedForObj instanceof Number n ? n.longValue()
                    : (issuedForObj == null ? null : Long.valueOf(issuedForObj.toString()));
            if (issuedFor == null || !issuedFor.equals(userId)) {
                log.warn("ConfirmTokenService.consume userId mismatch expected={} actual={}", userId, issuedFor);
                return null;
            }
            Object paramsObj = map.get("params");
            @SuppressWarnings("unchecked")
            Map<String, Object> params = paramsObj instanceof Map ? (Map<String, Object>) paramsObj : Map.of();
            long createdAt = map.get("createdAt") instanceof Number cn ? cn.longValue() : 0L;
            return new PendingAction(action, userId, params, createdAt);
        } catch (Exception e) {
            log.warn("ConfirmTokenService.consume deserialize failed, userId={}", userId, e);
            return null;
        }
    }

    private static String key(Long userId, String token) {
        return RedisKeyConstants.AI_CONFIRM_TOKEN + userId + ":" + token;
    }
}
