package com.snowvictor.renthousebackend.modules.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "预约创建 DTO")
public class AppointmentCreateDTO {

    @Schema(description = "房源ID", required = true)
    @NotNull(message = "房源ID不能为空")
    private Long houseId;

    @Schema(description = "预约日期 yyyy-MM-dd", required = true)
    @NotBlank(message = "预约日期不能为空")
    private String appointDate;

    @Schema(description = "预约开始时间 HH:mm", required = true)
    @NotBlank(message = "预约开始时间不能为空")
    private String appointStart;

    @Schema(description = "预约结束时间 HH:mm", required = true)
    @NotBlank(message = "预约结束时间不能为空")
    private String appointEnd;

    @Schema(description = "时间段编码，如 AM_09_12", required = true)
    @NotBlank(message = "时间段编码不能为空")
    private String timeSlotCode;

    @Schema(description = "时间段文案，如 上午")
    private String timeSlotText;

    @Schema(description = "联系人姓名", required = true)
    @NotBlank(message = "联系人不能为空")
    private String contactName;

    @Schema(description = "联系人电话", required = true)
    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;

    @Schema(description = "备注信息")
    private String message;
}
