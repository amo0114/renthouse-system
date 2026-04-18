package com.snowvictor.renthousebackend.modules.ai.tools.confirm;

import java.util.Map;

/**
 * AI 写操作二次确认承载记录。
 *
 * @param action    待执行动作名（{@code createAppointment} / {@code cancelAppointment} 等）
 * @param userId    发起用户，保证跨用户 token 不可复用
 * @param params    用户已确认的参数快照
 * @param createdAt issue 时间戳（ms），审计用
 */
public record PendingAction(String action, Long userId, Map<String, Object> params, long createdAt) {
}
