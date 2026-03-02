package com.snowvictor.renthousebackend.modules.bill.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 账单状态枚举
 */
@Getter
@AllArgsConstructor
public enum BillStatusEnum implements BaseEnum {

    WAIT_PAY(0, "待支付"),
    PAID(1, "已支付"),
    OVERDUE(2, "已逾期"),
    INVALID(3, "已作废"),
    REFUNDED(4, "已退还");

    @EnumValue
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static BillStatusEnum fromCode(Integer code) {
        for (BillStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
