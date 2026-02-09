package com.snowvictor.renthousebackend.modules.bill.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PaymentRecordPageVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String payNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long billId;

    private String billNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long houseId;

    private String houseTitle;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long payerId;

    private String payerName;
    private String payerAvatar;

    private BigDecimal payAmount;
    private Byte payType;
    private Byte status;
    private LocalDateTime payTime;
}
