package com.snowvictor.renthousebackend.modules.agreement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "合同签署参数")
public class SignDTO {

    @Schema(description = "签名图片URL")
    @NotBlank(message = "签名图片不能为空")
    private String signUrl;
}
