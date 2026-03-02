package com.snowvictor.renthousebackend.modules.agreement.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 合同状态枚举
 */
@Getter
@AllArgsConstructor
public enum AgreementStatusEnum implements BaseEnum {

    WAIT_SIGN(0, "待签署"),
    WAIT_LANDLORD_SIGN(1, "待房东签"),
    WAIT_TENANT_SIGN(2, "待租客签"),
    EFFECTIVE(3, "已生效"),
    EXPIRED(4, "已到期"),
    TERMINATED(5, "已解约"),
    INVALID(6, "已作废");

    @EnumValue
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static AgreementStatusEnum fromCode(Integer code) {
        for (AgreementStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
