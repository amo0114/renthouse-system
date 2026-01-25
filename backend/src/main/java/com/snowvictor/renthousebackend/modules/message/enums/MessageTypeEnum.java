package com.snowvictor.renthousebackend.modules.message.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 消息类型枚举
 */
@Getter
@AllArgsConstructor
public enum MessageTypeEnum implements BaseEnum {

    SYSTEM(1, "系统通知"),
    APPOINTMENT(2, "预约提醒"),
    BILL(3, "账单提醒"),
    AGREEMENT(4, "合同提醒"),
    REPAIR(5, "报修通知");

    @EnumValue
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static MessageTypeEnum fromCode(Integer code) {
        for (MessageTypeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
