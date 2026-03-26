package com.snowvictor.renthousebackend.modules.agreement.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementTimeoutMsg;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * @Author: MoYuan
 * @Date: 2026/2/8
 * @Description: TODO
 */

@Component
@Slf4j
@RequiredArgsConstructor
public class AgreementTimeoutProducer {

    private final RabbitTemplate rabbitTemplate;
    private final MessageConverter messageConverter;

    public void sendTimeoutCheckAfterCommit(Long agreementId, LocalDateTime deadline){
        runAfterCommit(() -> sendTimeoutCheck(agreementId,deadline));
    }

    private void sendTimeoutCheck(Long agreementId, LocalDateTime deadline) {
        if (agreementId == null || deadline == null) return;

        // 1. 计算延迟时间
        long delayMs = Math.max(0, Duration.between(LocalDateTime.now(), deadline).toMillis());
        int xDelay = (int) Math.min(delayMs, Integer.MAX_VALUE);

        // 2. 构造消息体
        AgreementTimeoutMsg payload = new AgreementTimeoutMsg();
        payload.setAgreementId(agreementId);
        payload.setDeadlineEpochMs(deadline.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());

        rabbitTemplate.convertAndSend(
                MqConstants.AGREEMENT_EXCHANGE,
                MqConstants.AGREEMENT_TIMEOUT_ROUTING_KEY,
                payload,
                message -> {
                    // 设置延迟时间
                    message.getMessageProperties().setHeader("x-delay", xDelay);
                    return message;
                }
        );
        log.info("超时合同发送成功 - agreementId: {}, xDelay: {}ms", agreementId, xDelay);
    }

    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()){
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    action.run();
                } catch (Exception e) {
                    log.error("合同超时处理消息推送失败!",e);
                }
            }
        });
    }
}
