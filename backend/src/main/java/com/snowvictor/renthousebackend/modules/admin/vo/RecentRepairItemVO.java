package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
    @Schema(description = "报修工单单条信息")
    public  class RecentRepairItemVO {

        @Schema(description = "报修记录ID", example = "101")
        private Long id;

        @Schema(description = "报修标题/问题描述", example = "水管漏水")
        private String title;

        @Schema(description = "报修类型（1=水电, 2=家电... 具体由前端映射）", example = "1")
        private Integer type;

        @Schema(description = "报修提交时间", example = "2023-10-07 09:30:00")
        private String createTime;
    }