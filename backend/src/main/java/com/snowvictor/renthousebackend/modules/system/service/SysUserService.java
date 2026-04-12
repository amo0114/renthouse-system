package com.snowvictor.renthousebackend.modules.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;

/**
 * 用户表 服务类
 * <p>
 * 核心用户服务，提供用户基础查询能力，供其他模块调用
 * 认证、个人资料、管理端操作已拆分到独立服务：
 * - {@link com.snowvictor.renthousebackend.modules.system.service.AuthService}
 * - {@link com.snowvictor.renthousebackend.modules.system.service.UserProfileService}
 * - {@link com.snowvictor.renthousebackend.modules.admin.service.AdminUserService}
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface SysUserService extends IService<SysUser> {

    /**
     * 根据用户名查询用户
     *
     * @param username 用户名
     * @return 用户信息
     */
    SysUser getByUsername(String username);

    /**
     * 检查用户名是否已存在
     *
     * @param username 用户名
     * @return true-已存在 false-不存在
     */
    boolean existsByUsername(String username);

    /**
     * 检查手机号是否已存在
     *
     * @param mobile 手机号
     * @return true-已存在 false-不存在
     */
    boolean existsByMobile(String mobile);

    /**
     * 更新用户最后登录信息
     *
     * @param userId 用户ID
     * @param ip     登录IP
     */
    void updateLoginInfo(Long userId, String ip);
}
