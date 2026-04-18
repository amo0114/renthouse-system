package com.snowvictor.renthousebackend.modules.ai.tools.request;

/**
 * 租客取消预约的 AI Tool 请求。
 *
 * @param appointmentId 预约 ID
 * @param reason        取消原因（可空）
 * @param confirmToken  二次确认 token；空代表预览，非空代表执行
 */
public record CancelAppointmentRequest(
        Long appointmentId,
        String reason,
        String confirmToken
) {
}
