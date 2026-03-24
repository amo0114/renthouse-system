package com.snowvictor.renthousebackend.modules.bill.task;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class BillGenerateJob {

    private final AgreementService agreementService;
    private final RentBillService rentBillService;

    /**
     * 每日凌晨4点执行：按付几周期生成租金账单
     * 建议 cron：0 0 4 * * ?
     * 逻辑：
     * 1. 扫描所有状态为 EFFECTIVE 的合同
     * 2. 根据付几周期与 payDay 生成下一期租金账单
     */
    @XxlJob("billGenerateJob")
    public void generateNextMonthBills() {
        long startTime = System.currentTimeMillis();
        XxlJobHelper.log("========== 账单生成任务开始 ==========");
        log.info("开始执行每日账单生成任务...");

        // 查询所有生效合同
        // TODO: 如果数据量大，应该分页处理或游标查询
        LambdaQueryWrapper<Agreement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE);
        List<Agreement> list = agreementService.list(wrapper);

        LocalDate today = LocalDate.now();

        int count = 0;
        int failed = 0;
        for (Agreement agreement : list) {
            try {
                int payMonths = parsePayMonths(agreement.getPayMethod());
                long rentBillCount = rentBillService.count(new LambdaQueryWrapper<RentBill>()
                        .eq(RentBill::getAgreementId, agreement.getId())
                        .eq(RentBill::getBillType, (byte) 1));
                LocalDate cycleStart = agreement.getStartDate().plusMonths(payMonths * rentBillCount);
                if (cycleStart.isAfter(agreement.getEndDate())) {
                    continue;
                }

                Integer payDay = agreement.getPayDay() != null ? agreement.getPayDay() : 5;
                int maxDay = cycleStart.lengthOfMonth();
                int day = Math.min(payDay, maxDay);
                LocalDate dueDate = cycleStart.withDayOfMonth(day);
                if (today.isBefore(dueDate)) {
                    continue;
                }

                String billMonth = cycleStart.format(DatePattern.NORM_MONTH_FORMATTER); // yyyy-MM
                rentBillService.createRentBill(agreement, dueDate, billMonth, payMonths);
                count++;
            } catch (Exception e) {
                failed++;
                log.error("生成账单失败: agreementId={}", agreement.getId(), e);
                XxlJobHelper.log("[ERROR] 生成账单失败: agreementId={}, error={}", agreement.getId(), e.getMessage());
            }
        }

        long cost = System.currentTimeMillis() - startTime;
        XxlJobHelper.log("========== 账单生成任务结束，共处理 {} 个合同，失败 {} 个，耗时 {} ms ==========", count, failed, cost);
        log.info("账单生成任务结束，共处理 {} 个合同，失败 {} 个，耗时 {} ms", count, failed, cost);
    }

    private int parsePayMonths(String payMethod) {
        if (payMethod == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        Pattern pattern = Pattern.compile("^y(\\d+)f(\\d+)$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(payMethod.trim());
        if (!matcher.matches()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        int payMonths = Integer.parseInt(matcher.group(2));
        if (payMonths < 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        return payMonths;
    }
}
