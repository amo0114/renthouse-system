package com.snowvictor.renthousebackend.modules.bill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 收入月度统计VO
 */
@Data
@Schema(description = "收入月度统计")
public class IncomeMonthlyVO {

    @Schema(description = "月份，格式：yyyy-MM")
    private String month;

    @Schema(description = "该月总收入")
    private BigDecimal income;

    @Schema(description = "该月订单数")
    private Integer orderCount;

    @Schema(description = "租金收入")
    private BigDecimal rentIncome;

    @Schema(description = "押金收入")
    private BigDecimal depositIncome;

    @Schema(description = "其他费用收入")
    private BigDecimal otherIncome;
}
