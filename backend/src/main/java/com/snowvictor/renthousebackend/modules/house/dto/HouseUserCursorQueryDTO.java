package com.snowvictor.renthousebackend.modules.house.dto;

import com.snowvictor.renthousebackend.common.entity.CursorPageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 用户端房源列表查询（游标分页）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "用户端房源列表查询条件（游标分页）")
public class HouseUserCursorQueryDTO extends CursorPageQuery {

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

    @Schema(description = "户型（如：1室、2室、3室+）")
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
