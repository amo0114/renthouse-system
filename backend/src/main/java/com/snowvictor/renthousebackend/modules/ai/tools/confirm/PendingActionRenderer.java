package com.snowvictor.renthousebackend.modules.ai.tools.confirm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 把写操作的「待确认」结果渲染为稳定 JSON 字符串。
 * <p>
 * 约定结构：
 * <pre>
 * {
 *   "status": "pending",
 *   "action": "createAppointment",
 *   "params": { ... },
 *   "confirmToken": "xxxx",
 *   "message": "请向用户展示以上参数，确认后带 confirmToken 重新调用。"
 * }
 * </pre>
 * LLM 返回该 JSON 给前端；前端识别到 {@code status=pending} 时弹窗展示，用户确认后把 token 带回下一轮。
 */
public final class PendingActionRenderer {

    private PendingActionRenderer() {}

    public static String renderPending(ObjectMapper objectMapper,
                                       String action,
                                       Map<String, Object> params,
                                       String confirmToken,
                                       String userHint) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", "pending");
        payload.put("action", action);
        payload.put("params", params == null ? Map.of() : params);
        payload.put("confirmToken", confirmToken);
        payload.put("message", userHint == null || userHint.isEmpty()
                ? "请向用户展示以上参数并获取确认，确认后带 confirmToken 重新调用当前工具。"
                : userHint);
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            return "{\"status\":\"error\",\"message\":\"渲染 pending 结果失败\"}";
        }
    }

    public static String renderOk(ObjectMapper objectMapper, String action, Map<String, Object> result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("status", "ok");
        payload.put("action", action);
        payload.put("result", result == null ? Map.of() : result);
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            return "{\"status\":\"error\",\"message\":\"渲染 ok 结果失败\"}";
        }
    }
}
