package com.snowvictor.renthousebackend.common.utils;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;

/**
 * <p>
 * 用户上下文工具类
 * 获取当前登录用户信息
 * </p>
 *
 * <h3>实现说明</h3>
 * <p>本类直接封装 Sa-Token 的 StpUtil，<b>没有使用 ThreadLocal</b>，因此：</p>
 * <ul>
 *   <li>✅ 不需要在拦截器中清理</li>
 *   <li>✅ 不存在线程复用导致的脏数据问题</li>
 *   <li>✅ 每次调用都是实时从 Redis Session 获取</li>
 * </ul>
 *
 * <h3>使用注意</h3>
 * <ul>
 *   <li>必须在 SaTokenConfig 拦截器之后调用，否则 Token 未解析</li>
 *   <li>白名单路径（如 /auth/login）中调用 getUser() 会返回 null</li>
 *   <li>异步线程（@Async）中无法获取用户信息，需手动传递 userId</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public class UserContext {

    private static final String USER_SESSION_KEY = "user";

    /**
     * 获取当前登录用户ID
     *
     * @return 用户ID，未登录返回 null
     */
    public static Long getUserId() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        return StpUtil.getLoginIdAsLong();
    }

    /**
     * 获取当前登录用户ID（必须登录）
     *
     * @return 用户ID
     * @throws cn.dev33.satoken.exception.NotLoginException 未登录时抛出异常
     */
    public static Long getRequiredUserId() {
        return StpUtil.getLoginIdAsLong();
    }

    /**
     * 获取当前登录用户信息
     *
     * @return 用户信息，未登录返回 null
     */
    public static SysUser getUser() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        return StpUtil.getSession().getModel(USER_SESSION_KEY, SysUser.class);
    }

    /**
     * 获取当前登录用户信息（必须登录）
     *
     * @return 用户信息
     * @throws cn.dev33.satoken.exception.NotLoginException 未登录时抛出异常
     */
    public static SysUser getRequiredUser() {
        return StpUtil.getSession().getModel(USER_SESSION_KEY, SysUser.class);
    }

    /**
     * 获取当前登录用户名
     */
    public static String getUsername() {
        SysUser user = getUser();
        return user != null ? user.getUsername() : null;
    }

    /**
     * 获取当前登录用户角色
     *
     * @return 角色枚举
     */
    public static UserRoleEnum getRole() {
        SysUser user = getUser();
        return user != null ? user.getRole() : null;
    }

    /**
     * 判断当前用户是否为管理员
     */
    public static boolean isAdmin() {
        UserRoleEnum role = getRole();
        return role == UserRoleEnum.ADMIN;
    }

    /**
     * 判断当前用户是否为房东
     */
    public static boolean isLandlord() {
        UserRoleEnum role = getRole();
        return role == UserRoleEnum.LANDLORD;
    }

    /**
     * 判断当前用户是否为租客
     */
    public static boolean isTenant() {
        UserRoleEnum role = getRole();
        return role == UserRoleEnum.TENANT;
    }

    /**
     * 判断是否已登录
     */
    public static boolean isLogin() {
        return StpUtil.isLogin();
    }

    /**
     * 更新Session中的用户信息
     * 当用户信息变更时调用（如修改昵称、头像等）
     */
    public static void updateUser(SysUser user) {
        if (StpUtil.isLogin()) {
            StpUtil.getSession().set(USER_SESSION_KEY, user);
        }
    }

    /**
     * 获取当前 Token
     */
    public static String getToken() {
        return StpUtil.getTokenValue();
    }
}

