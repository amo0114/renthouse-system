package com.snowvictor.renthousebackend.modules.agreement.vo;

import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "合同详情VO")
public class AgreementDetailVO extends Agreement {


    @Schema(description = "状态码")
    private Integer statusCode;

    @Schema(description = "状态文案")
    private String statusText;
    
    @Schema(description = "房源标题")
    private String houseTitle;

    @Schema(description = "房源地址")
    private String houseAddress;

    @Schema(description = "房东姓名")
    private String landlordName;

    @Schema(description = "房东手机号")
    private String landlordMobile;

    @Schema(description = "租客姓名")
    private String tenantName;

    @Schema(description = "租客手机号")
    private String tenantMobile;
}
