package com.snowvictor.renthousebackend.common.notification;

import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 通知请求对象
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
     */
    private MessageTypeEnum type;

    /**
     * 业务类型（用于去重）
     */
    private String bizType;

    /**
     * 业务ID（用于去重）
     */
    private Long bizId;
}
