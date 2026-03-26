package com.snowvictor.renthousebackend.common.notification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息实体 DTO
 * 用于 common 层与 modules 层之间传输消息数据
 *
 * <p>设计说明：
 * <ul>
 *   <li>使用 String 类型的 type 字段，避免依赖 modules 层的枚举</li>
 *   <li>独立于 modules/message/entity/SysMessage，解耦合</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageEntity {

    /**
     * 消息ID
     */
    private Long id;

    /**
     * 接收人ID
     */
    private Long userId;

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
     * 使用字符串避免依赖枚举: AGREEMENT, APPOINTMENT, REPAIR, BILL, SYSTEM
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

    /**
     * 是否已读
     */
    private Byte isRead;
}
