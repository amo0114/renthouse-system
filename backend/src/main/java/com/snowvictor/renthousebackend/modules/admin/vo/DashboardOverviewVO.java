package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 后台首页 - 整体统计概览 VO（包含顶部卡片 + 房源状态分布饼图）
 */
@Data
@Schema(description = "后台首页统计概览数据")
public class DashboardOverviewVO {

    @Schema(description = "总用户数", example = "100")
    private Long totalUsers;

    @Schema(description = "总房源数量", example = "50")
    private Long totalHouses;

    @Schema(description = "当前有效合同数量", example = "20")
    private Long activeAgreements;

    // 建议用 Long 存分，避免精度问题，前端除100展示
    @Schema(description = "本月累计收入（单位：分，建议前端格式化为元）", example = "5000000")
    private Long monthlyIncome;

    @Schema(description = "房源状态分布统计")
    private HouseStatusVO houseStatus;
}