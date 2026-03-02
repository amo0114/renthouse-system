package com.snowvictor.renthousebackend.modules.agreement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Schema(description = "合同申请参数")
public class AgreementApplyDTO {

    @Schema(description = "房源ID")
    @NotNull(message = "房源ID不能为空")
    private Long houseId;

    @Schema(description = "租期开始日期")
    @NotNull(message = "租期开始日期不能为空")
    private LocalDate startDate;

    @Schema(description = "租期结束日期")
    @NotNull(message = "租期结束日期不能为空")
    private LocalDate endDate;

    @Schema(description = "月租金(确认)")
    @NotNull(message = "租金不能为空")
    private BigDecimal rentMoney;

    @Schema(description = "押金(确认)")
    private BigDecimal depositMoney;

    @Schema(description = "付款方式(如押一付三)")
    private String payMethod;

    @Schema(description = "每月付款日")
    private Integer payDay;
}
