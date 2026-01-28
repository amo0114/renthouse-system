package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 后台首页 - 最新报修工单列表（默认取最近的5条）
 */
@Data
@Schema(description = "最新报修/维修请求列表")
public class DashboardRecentRepairVO {

    @Schema(description = "符合条件的总条数", example = "5")
    private Integer total;

    @Schema(description = "报修列表（默认最新5条）")
    private List<RecentRepairItemVO> list;
}