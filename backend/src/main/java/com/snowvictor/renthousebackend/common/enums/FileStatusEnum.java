package com.snowvictor.renthousebackend.common.enums;

import com.baomidou.mybatisplus.annotation.IEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件状态枚举
 */
@Getter
@AllArgsConstructor
public enum FileStatusEnum implements IEnum<Integer> {

    TEMP(0, "临时/未绑定"),
    BOUND(1, "已绑定业务"),
    TO_DELETE(2, "待删除"),
    DELETING(3, "删除中"),
    DELETED(4, "已彻底删除"),
    DELETE_FAIL(5, "删除失败");

    // 标记这个字段为数据库存储的值
    private final Integer value;
    private final String description;

    @Override
    public Integer getValue() {
        return this.value;
    }
}