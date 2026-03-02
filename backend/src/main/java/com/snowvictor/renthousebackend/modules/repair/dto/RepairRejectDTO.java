package com.snowvictor.renthousebackend.modules.repair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RepairRejectDTO {

    /**
     * 拒绝原因
     */
    @NotBlank(message = "拒绝原因不能为空")
    @Size(max = 200, message = "拒绝原因不能超过200字")
    private String rejectReason;
}
