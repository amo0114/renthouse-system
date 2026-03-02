package com.snowvictor.renthousebackend.modules.ai.tools;

import com.snowvictor.renthousebackend.modules.ai.tools.result.IncomeOverviewResult;
import com.snowvictor.renthousebackend.modules.bill.service.IncomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/**
 * 基于 @Tool 注解的工具示例（管理员场景）
 */
@Component
@RequiredArgsConstructor
public class AdminAnnotatedTools {

    private final IncomeService incomeService;

    @Tool(
            name = "getPlatformIncomeOverviewByAnnotation",
            description = "获取平台整体收入概览（管理员场景）。返回累计收入、本月收入、待收款、今日收入等关键指标。"
    )
    public IncomeOverviewResult getPlatformIncomeOverviewByAnnotation() {
        return IncomeOverviewResult.from(incomeService.getPlatformOverview());
    }
}
