package com.snowvictor.renthousebackend.modules.bill.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理端账单分页查询条件")
public class AdminBillPageQueryDTO extends PageQuery {

    @Schema(description = "账单编号")
    private String billNo;

    @Schema(description = "账单月份 yyyy-MM")
    private String billMonth;

    @Schema(description = "账单状态")
    private Integer status;

    @Schema(description = "账单类型")
    private Integer billType;
}
