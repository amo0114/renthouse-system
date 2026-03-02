package com.snowvictor.renthousebackend.modules.bill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 收入概览VO
 */
@Data
@Schema(description = "收入概览")
public class IncomeOverviewVO {

    @Schema(description = "累计总收入")
    private BigDecimal totalIncome;

    @Schema(description = "本月收入")
    private BigDecimal monthIncome;

    @Schema(description = "本月订单数")
    private Integer monthOrderCount;

    @Schema(description = "待收款金额（待支付的账单）")
    private BigDecimal pendingAmount;

    @Schema(description = "待收款订单数")
    private Integer pendingCount;

    @Schema(description = "昨日收入")
    private BigDecimal yesterdayIncome;

    @Schema(description = "今日收入")
    private BigDecimal todayIncome;
}
