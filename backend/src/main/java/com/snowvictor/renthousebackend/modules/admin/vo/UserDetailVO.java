package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @author MoYuan
 */
@Data
@Builder
@Schema(description = "用户信息 VO")
public class UserDetailVO {

    private Long id;
    private String username;
    private String nickname;

    private String avatar;
    private Integer gender;
    private Integer role;
    private Integer status;

    private String realName;
    private String idCard;
    private String mobile;
    private String email;

    private LocalDateTime lastLoginTime;
    private String lastLoginIp;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
