package com.snowvictor.renthousebackend.common.task;

import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 账单逾期兜底扫描任务
 * 用于处理 MQ 消息丢失等情况导致的逾期账单未被标记的问题
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillOverdueScanTask {

    private final RentBillService rentBillService;

    /**
     * 兜底扫描：标记逾期账单
     * 建议 cron：0 5 0 * * ? （每日凌晨 0:05 执行）
     */
    @XxlJob("billOverdueScanTask")
    public void scan() {
        int batchSize = 200;
        int total = 0;

        while (true) {
            int affected = rentBillService.markOverdueBatch(batchSize);
            if (affected <= 0) {
                break;
            }
            total += affected;
            // 防止一次跑太久
            if (total >= 5000) {
                break;
            }
        }

        XxlJobHelper.log("billOverdueScanTask done, totalMarked={}", total);
        log.info("[BILL-OVERDUE-JOB] done, totalMarked={}", total);
    }
}
