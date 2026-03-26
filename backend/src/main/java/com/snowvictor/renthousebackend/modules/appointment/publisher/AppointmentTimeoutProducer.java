package com.snowvictor.renthousebackend.modules.appointment.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentTimeoutMsg;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 预约超时消息生产者
 * 负责发送预约超时延迟消息到 MQ
 *
 * <p>业务场景：
 * <ul>
 *   <li>创建预约后，发送延迟消息，到期检查是否需要自动取消（未确认）</li>
 *   <li>确认预约后，发送延迟消息，到期检查是否爽约（未到场）</li>
 * </ul>
 *
 * @author MoYuan
 * @date 2026/02/21
 * @see com.snowvictor.renthousebackend.common.listener.AppointmentTimeoutConsumer
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class AppointmentTimeoutProducer {

    private final RabbitTemplate rabbitTemplate;
    private final MessageConverter messageConverter;

    /**
     * 事务提交后发送超时检查消息
     *
     * @param appointmentId 预约ID
     * @param deadline      截止时间（appoint_start 或 appoint_end）
     * @param expireType    过期类型：CANCEL(未确认取消) / NO_SHOW(爽约)
     */
    public void sendTimeoutCheckAfterCommit(Long appointmentId, LocalDateTime deadline, String expireType) {
        runAfterCommit(() -> sendTimeoutCheck(appointmentId, deadline, expireType));
    }

    /**
     * 发送延迟消息
     */
    private void sendTimeoutCheck(Long appointmentId, LocalDateTime deadline, String expireType) {
        if (appointmentId == null || deadline == null) {
            return;
        }

        // 1. 计算延迟时间
        long delayMs = Math.max(0, Duration.between(LocalDateTime.now(), deadline).toMillis());
        int xDelay = (int) Math.min(delayMs, Integer.MAX_VALUE);

        // 2. 构造消息体
        AppointmentTimeoutMsg payload = new AppointmentTimeoutMsg();
        payload.setAppointmentId(appointmentId);
        payload.setExpireType(expireType);
        payload.setDeadlineEpochMs(deadline.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());

        // 3. 发送延迟消息
        rabbitTemplate.convertAndSend(
                MqConstants.APPOINTMENT_EXCHANGE,
                MqConstants.APPOINTMENT_TIMEOUT_ROUTING_KEY,
                payload,
                message -> {
                    message.getMessageProperties().setHeader("x-delay", xDelay);
                    return message;
                }
        );
        log.info("[APPOINTMENT-TIMEOUT] 发送延迟消息成功, appointmentId={}, expireType={}, xDelay={}ms",
                appointmentId, expireType, xDelay);
    }

    /**
     * 在事务提交后执行动作
     * 避免消息先于数据库提交，导致消费者查询不到数据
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
                    log.error("[APPOINTMENT-TIMEOUT] 发送延迟消息失败", e);
                }
            }
        });
    }
}
