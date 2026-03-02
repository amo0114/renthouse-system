package com.snowvictor.renthousebackend.modules.ai.tools.request;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.math.BigDecimal;

/**
 * 房源搜索 Tool 入参
 * <p>
 * LLM 会根据字段描述决定传什么值，所有字段均可选（LLM 不传则为 null）。
 * </p>
 */
public record HouseSearchRequest(
        @JsonPropertyDescription("城市名称，例如'北京'、'上海'、'广州'") String city,
        @JsonPropertyDescription("区县名称，例如'朝阳区'、'浦东新区'") String district,
        @JsonPropertyDescription("最低月租金（元），例如 2000") BigDecimal minRent,
        @JsonPropertyDescription("最高月租金（元），例如 5000") BigDecimal maxRent,
        @JsonPropertyDescription("户型筛选，例如'1室'、'2室'、'3室+'") String roomType,
        @JsonPropertyDescription("关键词，按房源标题或地址模糊搜索") String keyword
) {}
