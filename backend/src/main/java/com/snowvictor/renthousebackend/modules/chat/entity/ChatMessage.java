package com.snowvictor.renthousebackend.modules.chat.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 聊天消息表
 */
@Data
@TableName("chat_message")
public class ChatMessage implements Serializable {

    /** 主键ID（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 会话ID */
    private Long sessionId;

    /** 发送人 */
    private Long fromUserId;

    /** 接收人 */
    private Long toUserId;

    /** 客户端消息ID（幂等防重） */
    private String clientMsgId;

    /** 消息类型 */
    private Integer contentType;

    /** 消息内容 */
    private String content;

    /** 上下文房源ID */
    private Long houseId;

    /** 文件ID */
    private String fileId;

    /** 业务类型 */
    private String bizType;

    /** 业务ID */
    private Long bizId;

    /** 服务端投递状态 */
    private Integer serverStatus;

    /** 是否已读 */
    private Integer isRead;

    /** 已读时间 */
    private LocalDateTime readTime;

    /** 是否撤回 */
    private Integer isRecalled;

    /** 撤回时间 */
    private LocalDateTime recallTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 逻辑删除 */
    @TableLogic
    private Byte isDeleted;
}
