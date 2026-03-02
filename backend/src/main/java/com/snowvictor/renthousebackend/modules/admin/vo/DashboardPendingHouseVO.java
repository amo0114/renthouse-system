package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "最新待审核房源列表")
public class DashboardPendingHouseVO {

    @Schema(description = "符合条件的总条数（用于提示还有多少未显示）", example = "10")
    private Integer total;

    @Schema(description = "房源列表（默认最新5条）")
    private List<PendingHouseItemVO> list;
}