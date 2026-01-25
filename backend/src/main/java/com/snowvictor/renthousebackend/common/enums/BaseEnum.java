package com.snowvictor.renthousebackend.common.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 基础枚举接口
 * 所有业务枚举都应实现此接口，以便统一处理序列化和数据库存储
 */
public interface BaseEnum {

    /**
     * 获取编码 (存储到数据库的值)
     * @return Integer
     */
    Integer getCode();

    /**
     * 获取名称 (展示给前端的值)
     * @return String
     */
    @JsonValue // 告诉 Jackson 序列化时使用这个字段的值
    String getName();
}
