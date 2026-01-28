package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "待审核房源单条信息")
public  class PendingHouseItemVO {

    @Schema(description = "房源ID", example = "1")
    private Long id;

    @Schema(description = "房源标题", example = "整租·阳光小区 2室1厅")
    private String title;

    @Schema(description = "月租金（单位：元）", example = "2500")
    private Integer rent;

    @Schema(description = "提交/创建时间", example = "2023-10-07 10:00:00")
    private String createTime;
    }