package com.snowvictor.renthousebackend.modules.admin.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.admin.service.DashboardService;
import com.snowvictor.renthousebackend.modules.admin.vo.DashboardOverviewVO;
import com.snowvictor.renthousebackend.modules.admin.vo.DashboardTrendVO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseAuditDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseOfflineDTO;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * @Author: MoYuan
 * @Date: 2026/1/5
 * @Description: 管理端数据统计
 */
@Tag(name = "后台数据统计", description = "管理员后台数据统计")
@RestController
@RequestMapping("/admin/dashboard")
@RequiredArgsConstructor
@Slf4j
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "首页数据统计", description = "后台首页 - 整体统计概览 ")
    @GetMapping("/statistics")
    public Result<DashboardOverviewVO> getStatistics() {
        DashboardOverviewVO overviewVO = dashboardService.getStatistics();
        return Result.success(overviewVO);
    }


    @Operation(summary = "获取趋势数据", description = "获取近7天或近30天的新增趋势数据")
    @GetMapping("/trend")
    public Result<DashboardTrendVO> getTrendData(
            @Parameter(description = "类型：week-近7天，month-近30天", example = "week")
            @RequestParam(defaultValue = "week") String type) {
        DashboardTrendVO trendVO = dashboardService.getRecentTrend(type);
        return Result.success(trendVO);
    }

}
