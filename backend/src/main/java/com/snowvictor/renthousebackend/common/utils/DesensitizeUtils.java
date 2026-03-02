package com.snowvictor.renthousebackend.common.utils;

import cn.hutool.core.util.StrUtil;

/**
 * <p>
 * 数据脱敏工具类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public class DesensitizeUtils {

    /**
     * 手机号脱敏
     * 示例：13812345678 -> 138****5678
     *
     * @param mobile 手机号
     * @return 脱敏后的手机号
     */
    public static String mobileDesensitize(String mobile) {
        if (StrUtil.isBlank(mobile) || mobile.length() < 11) {
            return mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(7);
    }

    /**
     * 身份证号脱敏
     * 示例：110101199001011234 -> 110101********1234
     *
     * @param idCard 身份证号
     * @return 脱敏后的身份证号
     */
    public static String idCardDesensitize(String idCard) {
        if (StrUtil.isBlank(idCard) || idCard.length() < 15) {
            return idCard;
        }
        return idCard.substring(0, 6) + "********" + idCard.substring(idCard.length() - 4);
    }

    /**
     * 邮箱脱敏
     * 示例：zhangsan@example.com -> z****n@example.com
     *
     * @param email 邮箱
     * @return 脱敏后的邮箱
     */
    public static String emailDesensitize(String email) {
        if (StrUtil.isBlank(email) || !email.contains("@")) {
            return email;
        }
        String[] parts = email.split("@");
        String name = parts[0];
        if (name.length() <= 2) {
            return name.charAt(0) + "***@" + parts[1];
        }
        return name.charAt(0) + "****" + name.charAt(name.length() - 1) + "@" + parts[1];
    }
}

