package com.snowvictor.renthousebackend.modules.agreement.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Schema(description = "合同列表VO")
public class AgreementPageVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "合同编号")
    private String contractNo;

    @Schema(description = "房源ID")
    private Long houseId;

    @Schema(description = "房源标题")
    private String houseTitle;

    @Schema(description = "房源封面")
    private String houseCover;

    @Schema(description = "房源地址")
    private String houseAddress;

    @Schema(description = "租客姓名")
    private String tenantName;

    @Schema(description = "房东姓名")
    private String landlordName;

    @Schema(description = "租期开始日期")
    private LocalDate startDate;

    @Schema(description = "租期结束日期")
    private LocalDate endDate;

    @Schema(description = "月租金")
    private BigDecimal rentMoney;

    @Schema(description = "状态")
    private Integer status;
    
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
