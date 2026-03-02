package com.snowvictor.renthousebackend.modules.system.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户角色枚举
 */
@Getter
@AllArgsConstructor
public enum UserRoleEnum implements BaseEnum {

    ADMIN(1, "管理员"),
    LANDLORD(2, "房东"),
    TENANT(3, "租客");

    @EnumValue // 标记存入数据库的值
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static UserRoleEnum fromCode(Integer code) {
        for (UserRoleEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
