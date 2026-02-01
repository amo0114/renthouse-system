package com.snowvictor.renthousebackend.modules.message.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;

import java.time.LocalDateTime;

/**
 * <p>
 * 系统消息表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
//@Accessors(chain = true)
@TableName("sys_message")
public class SysMessage extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 接收人ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 消息标题
     */
    @TableField("title")
    private String title;

    /**
     * 消息内容
     */
    @TableField("content")
    private String content;

    /**
     * 类型: 1-系统通知 2-预约提醒 3-账单提醒 4-合同提醒 5-报修通知
     */
    @TableField("type")
    private MessageTypeEnum type;

    /**
     * 关联业务类型
     */
    @TableField("biz_type")
    private String bizType;

    /**
     * 关联业务ID
     */
    @TableField("biz_id")
    private Long bizId;

    /**
     * 已读状态: 0-未读 1-已读
     */
    @TableField("is_read")
    private Byte isRead;

    /**
     * 阅读时间
     */
    @TableField("read_time")
    private LocalDateTime readTime;

    @TableField(exist = false)
    private Byte isDeleted;
}
