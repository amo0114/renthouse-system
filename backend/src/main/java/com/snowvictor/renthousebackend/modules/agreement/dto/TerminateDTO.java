package com.snowvictor.renthousebackend.modules.agreement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "解约参数")
public class TerminateDTO {

    @Schema(description = "解约原因")
    @NotBlank(message = "解约原因不能为空")
    private String terminateReason;
}
