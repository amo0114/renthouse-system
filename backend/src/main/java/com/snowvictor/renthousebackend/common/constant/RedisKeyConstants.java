package com.snowvictor.renthousebackend.common.constant;

/**
 * <p>
 * Redis Key 常量
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public class RedisKeyConstants {

    /**
     * 基础前缀
     */
    public static final String PREFIX = "rent:";

    /**
     * 登录失败次数 Key
     * 完整格式: rent:login:fail:{username}
     */
    public static final String LOGIN_FAIL_COUNT = PREFIX + "login:fail:";

    /**
     * 登录失败锁定 Key
     * 完整格式: rent:login:lock:{username}
     */
    public static final String LOGIN_LOCK = PREFIX + "login:lock:";

    /**
     * 用户Session Key
     * 完整格式: rent:user:session:{userId}
     */
    public static final String USER_SESSION = PREFIX + "user:session:";
}

