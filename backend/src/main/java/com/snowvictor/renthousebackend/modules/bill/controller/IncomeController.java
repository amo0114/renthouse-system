package com.snowvictor.renthousebackend.modules.bill.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.bill.service.IncomeService;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeMonthlyVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeOverviewVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeRecordVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeTrendVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 收入统计控制器
 */
@RestController
@RequestMapping("/bill/income")
@Tag(name = "收入统计管理")
@RequiredArgsConstructor
public class IncomeController {

    private final IncomeService incomeService;

    @Operation(summary = "房东收入概览")
    @GetMapping("/landlord/overview")
    public Result<IncomeOverviewVO> getLandlordOverview() {
        Long landlordId = UserContext.getRequiredUserId();
        return Result.success(incomeService.getLandlordOverview(landlordId));
    }

    @Operation(summary = "房东收入明细列表")
    @GetMapping("/landlord/records")
    public Result<IPage<IncomeRecordVO>> getLandlordRecords(
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Long landlordId = UserContext.getRequiredUserId();
        return Result.success(incomeService.getLandlordRecords(landlordId, pageNo, pageSize));
    }

    @Operation(summary = "房东月度收入统计")
    @GetMapping("/landlord/monthly")
    public Result<List<IncomeMonthlyVO>> getLandlordMonthlyStats(
            @RequestParam(required = false) Integer year) {
        Long landlordId = UserContext.getRequiredUserId();
        return Result.success(incomeService.getLandlordMonthlyStats(landlordId, year));
    }

    @Operation(summary = "房东收入趋势")
    @GetMapping("/landlord/trend")
    public Result<IncomeTrendVO> getLandlordTrend(
            @RequestParam(defaultValue = "7") Integer days) {
        Long landlordId = UserContext.getRequiredUserId();
        return Result.success(incomeService.getLandlordTrend(landlordId, days));
    }

    @Operation(summary = "平台收入概览（管理端）")
    @GetMapping("/platform/overview")
    public Result<IncomeOverviewVO> getPlatformOverview() {
        return Result.success(incomeService.getPlatformOverview());
    }

    @Operation(summary = "平台收入趋势（管理端）")
    @GetMapping("/platform/trend")
    public Result<IncomeTrendVO> getPlatformTrend(
            @RequestParam(defaultValue = "7") Integer days) {
        return Result.success(incomeService.getPlatformTrend(days));
    }
}
