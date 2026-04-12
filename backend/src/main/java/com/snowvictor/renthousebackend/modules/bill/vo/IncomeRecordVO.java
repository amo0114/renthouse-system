package com.snowvictor.renthousebackend.modules.bill.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收入明细VO
 */
@Data
@Schema(description = "收入明细")
public class IncomeRecordVO {

    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "支付记录ID")
    private Long id;

    @Schema(description = "支付单号")
    private String payNo;

    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "账单ID")
    private Long billId;

    @Schema(description = "账单编号")
    private String billNo;

    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "房源ID")
    private Long houseId;

    @Schema(description = "房源标题")
    private String houseTitle;

    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "付款人ID")
    private Long payerId;

    @Schema(description = "付款人姓名")
    private String payerName;

    @Schema(description = "付款人头像")
    private String payerAvatar;

    @Schema(description = "支付金额")
    private BigDecimal payAmount;

    @Schema(description = "支付类型：1-租金 2-押金 3-水费 4-电费 5-燃气费 6-物业费 7-其他")
    private Byte payType;

    @Schema(description = "支付类型名称")
    private String payTypeName;

    @Schema(description = "账单月份")
    private String billMonth;

    @Schema(description = "支付时间")
    private LocalDateTime payTime;

    @Schema(description = "租客ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long tenantId;

    @Schema(description = "租客姓名")
    private String tenantName;
}
