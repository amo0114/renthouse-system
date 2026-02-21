package com.snowvictor.renthousebackend.modules.bill.vo;

import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理端账单列表VO")
public class AdminBillPageVO extends RentBill {

    @Schema(description = "房源标题")
    private String houseTitle;

    @Schema(description = "租客姓名")
    private String tenantName;

    @Schema(description = "租客用户名")
    private String tenantUsername;
}
