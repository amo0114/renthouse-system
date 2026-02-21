package com.snowvictor.renthousebackend.modules.bill.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "账单支付参数")
public class BillPayDTO {

    @Schema(description = "支付方式: 1-支付宝 2-微信 3-银行卡 4-现金")
    @NotNull(message = "支付方式不能为空")
    private Integer payType;

    @Schema(description = "支付金额(模拟支付时校验用)")
    private BigDecimal payAmount;
}
