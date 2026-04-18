package com.snowvictor.renthousebackend.modules.ai.observability;

import org.slf4j.MDC;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * AI 链路 MDC 上下文管理。
 * <p>
 * 标准字段：
 * <ul>
 *   <li>{@link #KEY_TRACE_ID} — 贯穿一次请求的 traceId，入口生成</li>
 *   <li>{@link #KEY_USER_ID} — 当前用户 ID</li>
 *   <li>{@link #KEY_SESSION_ID} — 业务会话 ID（非隔离形式）</li>
 *   <li>{@link #KEY_ROLE} — TENANT / LANDLORD / ADMIN</li>
 * </ul>
 * 与 {@link ReactorContextPropagationConfig} 协同，保证 Reactor 异步线程切换后字段不丢失。
 */
public final class AiMdcContext {

    public static final String KEY_TRACE_ID = "traceId";
    public static final String KEY_USER_ID = "userId";
    public static final String KEY_SESSION_ID = "sessionId";
    public static final String KEY_ROLE = "role";

    private AiMdcContext() {}

    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    public static void put(String traceId, Long userId, String sessionId, String role) {
        if (traceId != null) MDC.put(KEY_TRACE_ID, traceId);
        if (userId != null) MDC.put(KEY_USER_ID, String.valueOf(userId));
        if (sessionId != null) MDC.put(KEY_SESSION_ID, sessionId);
        if (role != null) MDC.put(KEY_ROLE, role);
    }

    public static Map<String, String> snapshot() {
        Map<String, String> snap = new HashMap<>(4);
        copy(snap, KEY_TRACE_ID);
        copy(snap, KEY_USER_ID);
        copy(snap, KEY_SESSION_ID);
        copy(snap, KEY_ROLE);
        return snap;
    }

    public static void restore(Map<String, String> snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            clear();
            return;
        }
        snapshot.forEach((k, v) -> {
            if (v == null) {
                MDC.remove(k);
            } else {
                MDC.put(k, v);
            }
        });
    }

    public static void clear() {
        MDC.remove(KEY_TRACE_ID);
        MDC.remove(KEY_USER_ID);
        MDC.remove(KEY_SESSION_ID);
        MDC.remove(KEY_ROLE);
    }

    private static void copy(Map<String, String> target, String key) {
        String val = MDC.get(key);
        if (val != null) target.put(key, val);
    }
}
