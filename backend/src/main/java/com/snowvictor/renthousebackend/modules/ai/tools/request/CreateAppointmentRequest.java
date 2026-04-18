package com.snowvictor.renthousebackend.modules.ai.tools.request;

/**
 * 租客创建预约的 AI Tool 请求。
 * <p>
 * 双模式：
 * <ul>
 *   <li>{@code confirmToken} 为空 → 走 dry-run，后端校验参数并返回 {@code confirmToken}</li>
 *   <li>{@code confirmToken} 有值 → 走真正执行，后端以 token 存档的参数为准</li>
 * </ul>
 */
public record CreateAppointmentRequest(
        Long houseId,
        String appointDate,
        String appointStart,
        String appointEnd,
        String timeSlotCode,
        String timeSlotText,
        String contactName,
        String contactPhone,
        String message,
        String confirmToken
) {
}
