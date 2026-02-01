package com.snowvictor.renthousebackend.modules.appointment.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "预约分页查询参数")
public class AppointmentQueryDTO extends PageQuery {

    @Schema(description = "预约状态: 0-待确认 1-已确认 2-已取消 3-已完成 4-已爽约")
    private Integer status;
}
