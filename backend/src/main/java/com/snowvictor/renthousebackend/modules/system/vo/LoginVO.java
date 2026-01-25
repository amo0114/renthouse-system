package com.snowvictor.renthousebackend.modules.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Builder;

@Data
@Builder
@Schema(description = "登录响应数据")
public class LoginVO {

    @Schema(description = "访问令牌")
    private String token;

    @Schema(description = "令牌过期时间戳(毫秒)")
    private Long tokenExpire;

    @Schema(description = "用户信息")
    private UserInfoVO userInfo;
}