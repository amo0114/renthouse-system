package com.snowvictor.renthousebackend.common.enums;

import lombok.Getter;

/**
 * 补偿状态枚举
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public enum CompensationStatusEnum {

    PENDING(0, "待处理"),
    SUCCESS(1, "成功"),
    FAILED(2, "失败");

    private final int code;
    private final String desc;

    CompensationStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
