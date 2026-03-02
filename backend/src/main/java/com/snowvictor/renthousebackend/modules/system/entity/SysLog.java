package com.snowvictor.renthousebackend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 操作日志表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@TableName("sys_log")
@Accessors(chain = true)
public class SysLog extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 重写父类 id 字段，并将类型改为 ASSIGN_ID (雪花算法)
     * 这样 MyBatis-Plus 会针对此实体类使用雪花算法，而不影响其他继承 BaseEntity 的表
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * sys_log 表无 update_time 和 is_deleted 字段，排除继承的映射
     */
    @Setter(AccessLevel.NONE)
    @TableField(exist = false)
    private Byte isDeleted;

    @Setter(AccessLevel.NONE)
    @TableField(exist = false)
    private java.time.LocalDateTime updateTime;


    /**
     * 操作人ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 操作人账号
     */
    @TableField("username")
    private String username;

    /**
     * 操作模块
     */
    @TableField("module")
    private String module;

    /**
     * 操作描述
     */
    @TableField("operation")
    private String operation;

    /**
     * 请求方法
     */
    @TableField("method")
    private String method;

    /**
     * 请求参数
     */
    @TableField("params")
    private String params;

    /**
     * 返回结果
     */
    @TableField("result")
    private String result;

    /**
     * 状态: 0-失败 1-成功
     */
    @TableField("status")
    private Byte status;

    /**
     * 错误信息
     */
    @TableField("error_msg")
    private String errorMsg;

    /**
     * 执行时长(ms)
     */
    @TableField("time")
    private Long time;

    /**
     * IP地址
     */
    @TableField("ip")
    private String ip;

    /**
     * 用户代理
     */
    @TableField("user_agent")
    private String userAgent;
}
