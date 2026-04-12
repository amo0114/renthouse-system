package com.snowvictor.renthousebackend.common.notification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通知请求对象
 *
 * <p>重构说明：
 * type 字段改为 String 类型，避免依赖 modules 层的枚举
 * 调用方应传入枚举的 name() 值，如: MessageTypeEnum.AGREEMENT.name()
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {

    /**
     * 接收人ID
     */
    private Long receiverId;

    /**
     * 消息标题
     */
    private String title;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 消息类型
     * 字符串类型，对应 MessageTypeEnum 的 name() 值
     * 如: AGREEMENT, APPOINTMENT, REPAIR, BILL, SYSTEM
     */
    private String type;

    /**
     * 业务类型（用于去重）
     */
    private String bizType;

    /**
     * 业务ID（用于去重）
     */
    private Long bizId;
}
