package com.snowvictor.renthousebackend.modules.house.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 房东端房源列表查询（Offset分页）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "房东端房源列表查询条件（Offset分页）")
public class HouseLandlordPageQueryDTO extends PageQuery {

    @Schema(description = "关键词（房源标题/地址）")
    private String keyword;

    @Schema(description = "状态: 0-审核中 1-已发布 2-已租出 3-已下架")
    private Integer status;

    @Schema(description = "行政区")
    private String district;

    @Schema(description = "朝向")
    private String orientation;

    @Schema(description = "付款方式")
    private String payMethod;

    @Schema(description = "装修情况")
    private String decoration;
}