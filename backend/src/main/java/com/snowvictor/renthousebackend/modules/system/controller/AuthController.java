package com.snowvictor.renthousebackend.modules.system.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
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

import java.util.HashMap;
import java.util.Map;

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
    @OperLog(module = "认证模块", operation = "用户登录", saveResult = false)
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
    @OperLog(module = "认证模块", operation = "用户登出")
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

    /**
     * 开发调试用：查看服务端解析到的 Token 信息（仅在开发/调试时使用）
     * 此接口已加入白名单，用于诊断 Token 问题
     */
    @Operation(summary = "调试：查看服务端Token信息 (仅开发时使用)")
    @GetMapping("/debugToken")
    public Result<Map<String, Object>> debugToken(jakarta.servlet.http.HttpServletRequest request) {
        Map<String, Object> info = new HashMap<>();

        // 1. 原始请求头
        info.put("rawAuthHeader", request.getHeader("Authorization"));

        // 2. Sa-Token 解析到的 token
        String tokenValue = StpUtil.getTokenValue();
        info.put("tokenValue", tokenValue);

        // 3. 登录状态
        info.put("isLogin", StpUtil.isLogin());

        // 4. 登录ID
        try {
            info.put("loginId", StpUtil.isLogin() ? StpUtil.getLoginIdAsLong() : null);
        } catch (Exception e) {
            info.put("loginId", null);
            info.put("loginError", e.getMessage());
        }

        // 5. Token 配置信息
        info.put("tokenName", cn.dev33.satoken.SaManager.getConfig().getTokenName());
        info.put("tokenPrefix", cn.dev33.satoken.SaManager.getConfig().getTokenPrefix());

        // 6. Token 剩余有效期（秒），-1 表示永不过期，-2 表示 Token 无效或不存在
        if (tokenValue != null) {
            long timeout = StpUtil.getTokenTimeout();
            info.put("tokenTimeout", timeout);
            info.put("tokenStatus", timeout == -2 ? "TOKEN_NOT_EXIST_OR_INVALID" : (timeout == -1 ? "NEVER_EXPIRE" : "VALID"));
        }

        return Result.success(info);
    }
}

