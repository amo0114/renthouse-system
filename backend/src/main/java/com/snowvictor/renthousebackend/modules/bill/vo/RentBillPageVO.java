package com.snowvictor.renthousebackend.modules.bill.vo;

import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "账单列表VO")
public class RentBillPageVO extends RentBill {

    @Schema(description = "房源标题")
    private String houseTitle;
}
