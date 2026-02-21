package com.snowvictor.renthousebackend.modules.house.dto;

import com.snowvictor.renthousebackend.common.entity.CursorPageQuery;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 房源分页查询条件
 * @Author: MoYuan
 * @Date: 2026/1/4
 * @Description: TODO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "房源列表分页查询条件")
public class HousePageQueryDTO extends CursorPageQuery {
    @Schema(description = "关键词（房源标题/地址）")
    private String keyword;

    @Schema(description = "状态: 0-禁用 1-正常")
    private Integer status;

    @Schema(description = "行政区")
    private String district;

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
}
