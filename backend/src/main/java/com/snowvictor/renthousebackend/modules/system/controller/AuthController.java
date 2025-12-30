package com.snowvictor.renthousebackend.modules.system.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.LoginDTO;
import com.snowvictor.renthousebackend.modules.system.dto.RegisterDTO;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.LoginVO;
import com.snowvictor.renthousebackend.modules.system.vo.UserInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证模块控制器
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "认证模块", description = "用户登录、注册、Token管理")
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private SysUserService sysUserService;

    /**
     * 用户登录
     */
    @Operation(summary = "用户登录", description = "通过用户名和密码登录系统，获取访问令牌")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO loginDTO) {
        LoginVO loginVO = sysUserService.login(loginDTO);
        return Result.success("登录成功", loginVO);
    }

    /**
     * 用户注册
     */
    @Operation(summary = "用户注册", description = "注册新用户，注册成功后自动登录")
    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody RegisterDTO registerDTO) {
        LoginVO loginVO = sysUserService.register(registerDTO);
        return Result.success("注册成功", loginVO);
    }

    /**
     * 用户登出
     */
    @Operation(summary = "用户登出", description = "退出登录，清除Token")
    @PostMapping("/logout")
    public Result<?> logout() {
        sysUserService.logout();
        return Result.success("登出成功");
    }

    /**
     * 获取当前用户信息
     */
    @Operation(summary = "获取用户信息", description = "获取当前登录用户的详细信息")
    @GetMapping("/userInfo")
    public Result<UserInfoVO> getUserInfo() {
        UserInfoVO userInfo = sysUserService.getCurrentUserInfo();
        return Result.success(userInfo);
    }

    /**
     * 刷新Token
     */
    @Operation(summary = "刷新Token", description = "刷新访问令牌，延长有效期")
    @PostMapping("/refresh")
    public Result<LoginVO> refreshToken() {
        LoginVO loginVO = sysUserService.refreshToken();
        return Result.success("Token刷新成功", loginVO);
    }
}
