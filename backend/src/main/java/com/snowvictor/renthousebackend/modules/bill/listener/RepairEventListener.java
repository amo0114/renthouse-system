package com.snowvictor.renthousebackend.modules.bill.listener;

import com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder;
import com.snowvictor.renthousebackend.modules.repair.event.RepairCompletedEvent;
import com.snowvictor.renthousebackend.modules.repair.service.RepairOrderService;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;

/**
 * 报修事件监听器
 *
 * <p>监听报修完成事件，创建维修账单。
 *
 * <p>使用 BEFORE_COMMIT 阶段执行，确保：
 * <ul>
 *   <li>账单创建失败时，整个事务回滚</li>
 *   <li>报修完成与账单创建保持原子性</li>
 *   <li>不会出现"报修已完成但账单缺失"的情况</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RepairEventListener {

    private final RentBillService rentBillService;
    private final RepairOrderService repairOrderService;

    /**
     * 监听报修完成事件，创建维修账单
     *
     * @param event 报修完成事件
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onRepairCompleted(RepairCompletedEvent event) {
        BigDecimal tenantAmount = event.getTenantAmount();

        // 如果租客承担金额为空或小于等于0，则不创建账单
        if (tenantAmount == null || tenantAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.info("[REPAIR-COMPLETED-EVENT] 租客无需承担费用，跳过账单创建: repairOrderId={}",
                    event.getRepairOrderId());
            return;
        }

        log.info("[REPAIR-COMPLETED-EVENT] 开始创建维修账单: repairOrderId={}, tenantAmount={}",
                event.getRepairOrderId(), tenantAmount);

        // 获取报修工单实体
        RepairOrder repairOrder = repairOrderService.getById(event.getRepairOrderId());
        if (repairOrder == null) {
            throw new IllegalStateException("报修工单不存在: repairOrderId=" + event.getRepairOrderId());
        }

        // 创建维修账单
        rentBillService.createRepairBill(repairOrder, tenantAmount);

        log.info("[REPAIR-COMPLETED-EVENT] 维修账单创建成功: repairOrderId={}", event.getRepairOrderId());
    }
}
