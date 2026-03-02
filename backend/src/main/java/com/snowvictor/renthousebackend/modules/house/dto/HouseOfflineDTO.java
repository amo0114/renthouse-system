package com.snowvictor.renthousebackend.modules.house.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 房源下架 DTO
 *
 * @author MoYuan
 */
@Data
@Schema(description = "房源下架请求")
public class HouseOfflineDTO {

    @NotBlank(message = "下架原因不能为空")
    @Schema(description = "下架原因", requiredMode = Schema.RequiredMode.REQUIRED)
    private String offlineReason;
}
