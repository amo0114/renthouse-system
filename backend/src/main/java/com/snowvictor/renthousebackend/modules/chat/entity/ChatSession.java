package com.snowvictor.renthousebackend.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 聊天会话表（模式B：按人唯一会话）
 */
@Data
@TableName("chat_session")
public class ChatSession implements Serializable {

    /** 主键ID（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 租客ID */
    private Long tenantId;

    /** 房东ID */
    private Long landlordId;

    /** 最近关联房源ID */
    private Long lastHouseId;

    /** 最后一条消息ID */
    private Long lastMsgId;

    /** 最后消息摘要 */
    private String lastMsgContent;

    /** 最后消息类型 */
    private Integer lastMsgType;

    /** 最后消息发送者 */
    private Long lastMsgSenderId;

    /** 最后消息时间 */
    private LocalDateTime lastMsgTime;

    /** 租客已读到的消息ID */
    private Long tenantReadMsgId;

    /** 房东已读到的消息ID */
    private Long landlordReadMsgId;

    /** 租客未读数 */
    private Integer tenantUnreadCount;

    /** 房东未读数 */
    private Integer landlordUnreadCount;

    /** 租客是否删除 */
    private Integer tenantDeleted;

    /** 房东是否删除 */
    private Integer landlordDeleted;

    /** 乐观锁 */
    @Version
    private Integer version;

    /** 会话状态 */
    private Integer status;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Byte isDeleted;
}
