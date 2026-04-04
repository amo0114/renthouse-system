package com.snowvictor.renthousebackend.modules.bill.task;

import com.snowvictor.renthousebackend.common.compensation.EventCompensationService;
import com.snowvictor.renthousebackend.common.entity.EventCompensation;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 账单作废补偿任务
 *
 * <p>处理 AFTER_COMMIT 事件失败后的账单作废补偿。
 *
 * <p>支持的事件类型：
 * <ul>
 *   <li>AGREEMENT_TERMINATED_BILL_VOID - 合同终止账单作废</li>
 *   <li>AGREEMENT_EXPIRED_BILL_VOID - 合同到期账单作废</li>
 * </ul>
 *
 * <p>并发安全：使用 CAS 锁定机制，确保同一记录不会被多个执行器同时处理。
 *
 * <p>建议 cron: 0 *&#47;5 * * * ? (每 5 分钟执行一次)
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillVoidCompensationJob {

    private static final String EVENT_TYPE_TERMINATED = "AGREEMENT_TERMINATED_BILL_VOID";
    private static final String EVENT_TYPE_EXPIRED = "AGREEMENT_EXPIRED_BILL_VOID";

    private static final int BATCH_SIZE = 100;
    private static final int MAX_TOTAL = 1000;

    private final EventCompensationService compensationService;
    private final RentBillService rentBillService;

    @XxlJob("billVoidCompensationJob")
    public void execute() {
        long startTime = System.currentTimeMillis();
        int totalProcessed = 0;
        int totalSuccess = 0;
        int totalFailed = 0;

        XxlJobHelper.log("========== 账单作废补偿任务开始 ==========");

        while (totalProcessed < MAX_TOTAL) {
            // 使用 CAS 锁定机制获取待处理的补偿记录
            List<EventCompensation> lockedList = compensationService.lockAndFetch(BATCH_SIZE);
            if (lockedList.isEmpty()) {
                break;
            }

            for (EventCompensation compensation : lockedList) {
                totalProcessed++;
                try {
                    processCompensation(compensation);
                    totalSuccess++;
                } catch (Exception e) {
                    totalFailed++;
                    log.error("[BILL-VOID-COMPENSATION] 处理补偿失败: id={}, eventType={}, bizId={}",
                            compensation.getId(), compensation.getEventType(), compensation.getBizId(), e);
                    XxlJobHelper.log("[ERROR] 处理失败: id={}, error={}", compensation.getId(), e.getMessage());
                }
            }

            if (lockedList.size() < BATCH_SIZE) {
                break;
            }
        }

        long cost = System.currentTimeMillis() - startTime;
        XxlJobHelper.log("========== 账单作废补偿任务完成，处理 {} 条，成功 {} 条，失败 {} 条，耗时 {} ms ==========",
                totalProcessed, totalSuccess, totalFailed, cost);
        log.info("[BILL-VOID-COMPENSATION] done, processed={}, success={}, failed={}, cost={}ms",
                totalProcessed, totalSuccess, totalFailed, cost);
    }

    /**
     * 处理单条补偿记录
     *
     * <p>注意：调用此方法前，记录已通过 CAS 锁定。
     */
    private void processCompensation(EventCompensation compensation) {
        Long compensationId = compensation.getId();
        String eventType = compensation.getEventType();
        Long bizId = compensation.getBizId();

        log.info("[BILL-VOID-COMPENSATION] 开始处理: id={}, eventType={}, bizId={}",
                compensationId, eventType, bizId);

        try {
            // 根据事件类型执行补偿逻辑
            if (EVENT_TYPE_TERMINATED.equals(eventType) || EVENT_TYPE_EXPIRED.equals(eventType)) {
                // 作废合同下的未支付账单（幂等操作）
                rentBillService.voidUnpaidBillsByAgreement(bizId);
            } else {
                log.warn("[BILL-VOID-COMPENSATION] 未知事件类型: eventType={}", eventType);
                compensationService.markFailed(compensationId, "未知事件类型: " + eventType);
                return;
            }

            // 标记成功
            boolean marked = compensationService.markSuccess(compensationId);
            if (marked) {
                log.info("[BILL-VOID-COMPENSATION] 补偿成功: id={}, eventType={}, bizId={}",
                        compensationId, eventType, bizId);
            } else {
                log.warn("[BILL-VOID-COMPENSATION] 标记成功失败（可能已被其他执行器处理）: id={}", compensationId);
            }

        } catch (Exception e) {
            // 标记失败，由服务计算下次重试时间
            boolean marked = compensationService.markFailed(compensationId, e.getMessage());
            if (marked) {
                log.warn("[BILL-VOID-COMPENSATION] 已标记失败: id={}, retryCount={}",
                        compensationId, compensation.getRetryCount() + 1);
            }
            throw e;
        }
    }
}
