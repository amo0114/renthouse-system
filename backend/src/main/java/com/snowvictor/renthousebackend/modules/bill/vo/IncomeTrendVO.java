package com.snowvictor.renthousebackend.modules.bill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 收入趋势VO（用于图表）
 */
@Data
@Schema(description = "收入趋势")
public class IncomeTrendVO {

    @Schema(description = "日期列表")
    private List<String> dates;

    @Schema(description = "收入金额列表")
    private List<BigDecimal> amounts;

    @Schema(description = "订单数量列表")
    private List<Integer> counts;
}
