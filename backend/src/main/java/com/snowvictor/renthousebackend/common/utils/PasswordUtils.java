package com.snowvictor.renthousebackend.common.utils;

import cn.hutool.crypto.digest.BCrypt;

/**
 * <p>
 * 密码工具类
 * 基于BCrypt算法的密码加密和验证
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public class PasswordUtils {

    /**
     * 加密密码
     *
     * @param rawPassword 原始密码
     * @return 加密后的密码
     */
    public static String encode(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    /**
     * 验证密码
     *
     * @param rawPassword     原始密码
     * @param encodedPassword 加密后的密码
     * @return 是否匹配
     */
    public static boolean matches(String rawPassword, String encodedPassword) {
        return BCrypt.checkpw(rawPassword, encodedPassword);
    }
}

