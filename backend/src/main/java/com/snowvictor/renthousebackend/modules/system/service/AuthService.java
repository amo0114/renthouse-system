package com.snowvictor.renthousebackend.modules.system.service;

import com.snowvictor.renthousebackend.modules.system.dto.LoginDTO;
import com.snowvictor.renthousebackend.modules.system.dto.RegisterDTO;
import com.snowvictor.renthousebackend.modules.system.vo.LoginVO;
import com.snowvictor.renthousebackend.modules.system.vo.UserInfoVO;

/**
 * 认证服务
 * <p>
 * 负责用户登录、注册、登出、Token 刷新等认证相关操作
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface AuthService {

    /**
     * 用户登录
     *
     * @param loginDTO 登录参数
     * @return 登录结果
     */
    LoginVO login(LoginDTO loginDTO);

    /**
     * 用户注册
     *
     * @param registerDTO 注册参数
     * @return 注册后自动登录的结果
     */
    LoginVO register(RegisterDTO registerDTO);

    /**
     * 用户登出
     */
    void logout();

    /**
     * 刷新Token
     *
     * @return 新的登录信息
     */
    LoginVO refreshToken();

    /**
     * 获取当前登录用户信息
     *
     * @return 用户信息
     */
    UserInfoVO getCurrentUserInfo();
}
