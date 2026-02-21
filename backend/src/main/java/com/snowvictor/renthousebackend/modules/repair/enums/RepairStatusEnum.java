package com.snowvictor.renthousebackend.modules.repair.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 报修状态枚举
 */
@Getter
@AllArgsConstructor
public enum RepairStatusEnum implements BaseEnum {

    WAIT_HANDLE(0, "待处理"),
    HANDLING(1, "处理中"),
    COMPLETED(2, "已完成"),
    CANCELLED(3, "已取消"),
    REJECTED(4, "已拒绝");

    @EnumValue
    private final Integer code;
    private final String name;

    @Override
    public Integer getCode() {
        return code;
    }

    public static RepairStatusEnum fromCode(Integer code) {
        for (RepairStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
