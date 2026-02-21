package com.snowvictor.renthousebackend.modules.admin.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理端预约分页查询条件")
public class AdminAppointmentPageQueryDTO extends PageQuery {

    @Schema(description = "预约编号")
    private String appointNo;

    @Schema(description = "预约日期 yyyy-MM-dd")
    private String appointDate;

    @Schema(description = "状态: 0-待确认 1-已确认 2-已取消 3-已完成 4-已爽约")
    private Integer status;

    @Schema(description = "房源ID")
    private Long houseId;

    @Schema(description = "房东ID")
    private Long landlordId;

    @Schema(description = "预约人手机号")
    private String contactPhone;
}
