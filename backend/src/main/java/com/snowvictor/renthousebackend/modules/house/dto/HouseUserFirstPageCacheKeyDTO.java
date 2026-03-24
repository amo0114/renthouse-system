package com.snowvictor.renthousebackend.modules.house.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 用户端房源列表第一页缓存 Key DTO
 *
 * <p>
 * 注意：此 DTO 仅用于构造 Redis Key，
 * 只包含“影响结果集”的筛选条件，
 * 不包含游标字段 / 页码字段。
 * </p>
 *
 * @Author: MoYuan
 * @Date: 2026/02/20
 */
@Data
@Schema(description = "用户端房源列表第一页缓存Key")
public class HouseUserFirstPageCacheKeyDTO {

    @Schema(description = "分页大小")
    private Integer pageSize;

    @Schema(description = "关键词（房源标题/地址）")
    private String keyword;

    @Schema(description = "城市")
    private String city;

    @Schema(description = "城市代码(adcode)")
    private String cityAdcode;

    @Schema(description = "行政区")
    private String district;

    @Schema(description = "区县代码(adcode)")
    private String districtAdcode;

    @Schema(description = "最低租金")
    private BigDecimal minRent;

    @Schema(description = "最高租金")
    private BigDecimal maxRent;

    @Schema(description = "户型（如：1室、2室）")
    private String roomType;

    @Schema(description = "朝向")
    private String orientation;

    @Schema(description = "付款方式")
    private String payMethod;

    @Schema(description = "装修情况")
    private String decoration;

    @Schema(description = "特色标签列表")
    private List<String> features;

    @Schema(description = "租赁类型: 1-整租 2-合租")
    private Byte rentType;
}
