package com.snowvictor.renthousebackend.modules.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "预约取消请求")
public class AppointmentCancelDTO {

    @Schema(description = "取消原因")
    private String reason;
}
