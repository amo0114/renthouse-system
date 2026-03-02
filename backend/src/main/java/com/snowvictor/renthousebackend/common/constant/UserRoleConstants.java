package com.snowvictor.renthousebackend.common.constant;

/**
 * <p>
 * 用户角色常量
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public class UserRoleConstants {

    /**
     * 管理员
     */
    public static final byte ADMIN = 1;

    /**
     * 房东
     */
    public static final byte LANDLORD = 2;

    /**
     * 租客
     */
    public static final byte TENANT = 3;

    /**
     * 根据角色代码获取角色名称
     */
    public static String getRoleName(Byte role) {
        if (role == null) {
            return "未知";
        }
        return switch (role) {
            case ADMIN -> "管理员";
            case LANDLORD -> "房东";
            case TENANT -> "租客";
            default -> "未知";
        };
    }
}

