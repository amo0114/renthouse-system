package com.snowvictor.renthousebackend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;

/**
 * <p>
 * 用户表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@TableName("sys_user")
@Accessors(chain = true)
public class SysUser extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 用户名
     */
    @TableField("username")
    private String username;

    /**
     * 密码(BCrypt加密)
     */
    @TableField("password")
    private String password;

    /**
     * 昵称
     */
    @TableField("nickname")
    private String nickname;

    /**
     * 手机号
     */
    @TableField("mobile")
    private String mobile;

    /**
     * 邮箱
     */
    @TableField("email")
    private String email;

    /**
     * 头像URL
     */
    @TableField("avatar")
    private String avatar;

    /**
     * 性别: 0-未知 1-男 2-女
     */
    @TableField("gender")
    private Byte gender;

    /**
     * 身份证号
     */
    @TableField("id_card")
    private String idCard;

    /**
     * 真实姓名
     */
    @TableField("real_name")
    private String realName;

    /**
     * 角色: 1-管理员 2-房东 3-租客
     */
    @TableField("role")
    private UserRoleEnum role;

    /**
     * 状态: 0-禁用 1-正常
     */
    @TableField("status")
    private Byte status;

    /**
     * 最后登录时间
     */
    @TableField("last_login_time")
    private LocalDateTime lastLoginTime;

    /**
     * 最后登录IP
     */
    @TableField("last_login_ip")
    private String lastLoginIp;
}
