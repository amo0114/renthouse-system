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
        @JsonPropertyDescription("城市名称，仅填城市本身，例如'杭州'、'杭州市'；若用户说'杭州西湖区'，应拆分为 city='杭州'、district='西湖区'") String city,
        @JsonPropertyDescription("城市代码(adcode)，已知时优先传，例如'330100'") String cityAdcode,
        @JsonPropertyDescription("区县名称，仅填区县本身，例如'西湖区'、'朝阳区'、'浦东新区'") String district,
        @JsonPropertyDescription("区县代码(adcode)，已知时优先传，例如'330106'") String districtAdcode,
        @JsonPropertyDescription("最低月租金（元），例如 2000；若用户未提预算请不要传 0，直接留空") BigDecimal minRent,
        @JsonPropertyDescription("最高月租金（元），例如 5000；若用户未提预算请不要传 0，直接留空") BigDecimal maxRent,
        @JsonPropertyDescription("户型筛选，例如'1室'、'2室'、'3室+'；用户说'一室'、'一居'、'单间'时应传 '1室'") String roomType,
        @JsonPropertyDescription("租赁方式：整租传 1，合租传 2；用户提到整租/合租时应填写") Byte rentType,
        @JsonPropertyDescription("关键词，按房源标题或地址模糊搜索") String keyword
) {}
