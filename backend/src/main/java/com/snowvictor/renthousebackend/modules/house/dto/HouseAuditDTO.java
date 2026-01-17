package com.snowvictor.renthousebackend.modules.house.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * @Author: MoYuan
 * @Date: 2026/1/5
 * @Description: 房源审核 DTO
 */
@Data
@Schema(description = "房源审核 DTO")
public class HouseAuditDTO {

    @NotNull(message = "状态不能为空")
    @Schema(description = "状态: 1-审核通过 3-审核拒绝", requiredMode = Schema.RequiredMode.REQUIRED)
    private Byte status;

    @Schema(description = "审核备注(拒绝时必填)")
    private String auditRemark;
}
