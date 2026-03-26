package com.snowvictor.renthousebackend.modules.bill.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 账单逾期检测消息生产者
 * 在账单创建时发送延迟消息，到期后自动检测是否逾期
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class BillOverdueProducer {

    private final RabbitTemplate rabbitTemplate;

    /**
     * 发送逾期检测延迟消息（事务提交后）
     * @param billId 账单ID
     * @param dueDate 应付日期
     */
    public void sendOverdueCheckAfterCommit(Long billId, LocalDate dueDate) {
        runAfterCommit(() -> sendOverdueCheck(billId, dueDate));
    }

    /**
     * 发送���期检测延迟消息
     * 延迟时间 = 到期日次日零点 - 当前时间
     */
    private void sendOverdueCheck(Long billId, LocalDate dueDate) {
        if (billId == null || dueDate == null) {
            return;
        }

        // 计算延迟时间：到期日次日凌晨触发
        LocalDateTime triggerTime = dueDate.plusDays(1).atTime(0, 5);
        long delayMs = Math.max(0, Duration.between(LocalDateTime.now(), triggerTime).toMillis());
        int xDelay = (int) Math.min(delayMs, Integer.MAX_VALUE);

        rabbitTemplate.convertAndSend(
                MqConstants.BILL_OVERDUE_EXCHANGE,
                MqConstants.BILL_OVERDUE_ROUTING_KEY,
                billId,
                message -> {
                    message.getMessageProperties().setHeader("x-delay", xDelay);
                    return message;
                }
        );

        log.info("账单逾期检测消息已发送 - billId: {}, delayMs: {}", billId, xDelay);
    }

    /**
     * 事务提交后执行
     */
    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    action.run();
                } catch (Exception e) {
                    log.error("账单逾期检测消息发送失败!", e);
                }
            }
        });
    }
}
