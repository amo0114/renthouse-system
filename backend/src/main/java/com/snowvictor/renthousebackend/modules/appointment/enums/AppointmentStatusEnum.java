package com.snowvictor.renthousebackend.modules.appointment.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 预约状态枚举
 */
@Getter
@AllArgsConstructor
public enum AppointmentStatusEnum implements BaseEnum {

    WAIT_CONFIRM(0, "待确认"),
    CONFIRMED(1, "已确认"),
    CANCELLED(2, "已取消"),
    COMPLETED(3, "已完成"),
    NO_SHOW(4, "已爽约");

    @EnumValue
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static AppointmentStatusEnum fromCode(Integer code) {
        for (AppointmentStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
