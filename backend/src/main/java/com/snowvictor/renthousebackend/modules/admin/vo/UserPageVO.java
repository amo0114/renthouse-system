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
@Schema(description = "用户列表分页 VO")
public class UserPageVO {

    private Long id;

    private String username;

    private String nickname;

    private String mobile;

    private Integer role;

    private Integer status;

    private LocalDateTime lastLoginTime;

    private LocalDateTime createTime;
}