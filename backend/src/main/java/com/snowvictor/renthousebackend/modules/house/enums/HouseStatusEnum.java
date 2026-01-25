package com.snowvictor.renthousebackend.modules.house.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 房源状态枚举
 */
@Getter
@AllArgsConstructor
public enum HouseStatusEnum implements BaseEnum {

    AUDITING(0, "审核中"),
    PUBLISHED(1, "已发布"),
    RENTED(2, "已租出"),
    OFF_SHELF(3, "已下架");

    @EnumValue
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static HouseStatusEnum fromCode(Integer code) {
        for (HouseStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
