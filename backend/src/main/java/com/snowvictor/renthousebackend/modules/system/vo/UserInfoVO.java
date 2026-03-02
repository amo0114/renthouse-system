package com.snowvictor.renthousebackend.modules.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户信息VO
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "用户信息")
public class UserInfoVO {

    @Schema(description = "用户ID", example = "1001")
    private Long id;

    @Schema(description = "用户名", example = "zhangsan")
    private String username;

    @Schema(description = "昵称", example = "张三")
    private String nickname;

    @Schema(description = "头像URL")
    private String avatar;

    @Schema(description = "手机号（脱敏）", example = "138****0001")
    private String mobile;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "性别: 0-未知 1-男 2-女", example = "1")
    private Integer gender;

    @Schema(description = "角色: 1-管理员 2-房东 3-租客", example = "3")
    private Integer role;

    @Schema(description = "角色名称", example = "租客")
    private String roleName;

    @Schema(description = "最后登录时间")
    private LocalDateTime lastLoginTime;

    @Schema(description = "最后登录IP")
    private String lastLoginIp;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}