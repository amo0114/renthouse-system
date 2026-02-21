package com.snowvictor.renthousebackend.modules.repair.dto;

import lombok.Data;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class RepairCompleteDTO {
    /**
     * 维修费用
     */
    @NotNull(message = "维修费用不能为空")
    @DecimalMin(value = "0", message = "维修费用不能为负数")
    private BigDecimal cost;

    /**
     * 费用承担: 1-房东 2-租客 3-共同
     */
    @NotNull(message = "费用承担方不能为空")
    @Min(value = 1, message = "费用承担方不合法")
    @Max(value = 3, message = "费用承担方不合法")
    private Byte costBearer;

    /**
     * 处理备注
     */
    private String handleRemark;
}
