package com.snowvictor.renthousebackend.modules.bill.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 账单逾期检测消息消费者
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BillOverdueListener {

    private final RentBillService rentBillService;

    @RabbitListener(queues = MqConstants.BILL_OVERDUE_QUEUE, containerFactory = "dlqAwareRabbitListenerContainerFactory")
    public void onMessage(Long billId) {
        if (billId == null) {
            log.warn("收到空账单ID，跳过处理");
            return;
        }

        RentBill bill = rentBillService.getById(billId);
        if (bill == null) {
            log.warn("账单不存在，跳过逾期检测: billId={}", billId);
            return;
        }

        // 只有待支付状态才标记逾期
        if (bill.getStatus() == BillStatusEnum.WAIT_PAY) {
            rentBillService.lambdaUpdate()
                    .eq(RentBill::getId, billId)
                    .eq(RentBill::getStatus, BillStatusEnum.WAIT_PAY)
                    .set(RentBill::getStatus, BillStatusEnum.OVERDUE)
                    .update();
            log.info("账单已标记逾期: billId={}, billNo={}", billId, bill.getBillNo());
        }
    }
}
