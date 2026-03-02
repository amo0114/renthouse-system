package com.snowvictor.renthousebackend.modules.ai.tools.result;

import com.snowvictor.renthousebackend.modules.bill.vo.IncomeOverviewVO;

import java.math.BigDecimal;

/**
 * 收入概览结果（精简版）
 */
public record IncomeOverviewResult(
        BigDecimal totalIncome,
        BigDecimal monthIncome,
        Integer monthOrderCount,
        BigDecimal pendingAmount,
        Integer pendingCount,
        BigDecimal yesterdayIncome,
        BigDecimal todayIncome
) {
    public static IncomeOverviewResult from(IncomeOverviewVO vo) {
        if (vo == null) {
            return new IncomeOverviewResult(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    0,
                    BigDecimal.ZERO,
                    0,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
            );
        }
        return new IncomeOverviewResult(
                defaultAmount(vo.getTotalIncome()),
                defaultAmount(vo.getMonthIncome()),
                vo.getMonthOrderCount() != null ? vo.getMonthOrderCount() : 0,
                defaultAmount(vo.getPendingAmount()),
                vo.getPendingCount() != null ? vo.getPendingCount() : 0,
                defaultAmount(vo.getYesterdayIncome()),
                defaultAmount(vo.getTodayIncome())
        );
    }

    private static BigDecimal defaultAmount(BigDecimal amount) {
        return amount != null ? amount : BigDecimal.ZERO;
    }
}
