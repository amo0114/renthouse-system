package com.snowvictor.renthousebackend.modules.agreement.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementTimeoutMsg;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * @Author: MoYuan
 * @Date: 2026/2/8
 * @Description: TODO
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgreementTimeoutConsumer {

    private final AgreementService agreementService;

    @RabbitListener(queues = MqConstants.AGREEMENT_TIMEOUT_QUEUE,containerFactory = "rabbitListenerContainerFactory")
    public void onTimeout(AgreementTimeoutMsg msg){
        if (msg == null || msg.getAgreementId() == null) return;
        Agreement ag = agreementService.getById(msg.getAgreementId());
        if (ag == null || (ag.getIsDeleted() != null && ag.getIsDeleted() == 1)) {
            return;
        }
        // 只处理流程中：0/1/2
        if (!(ag.getStatus() == AgreementStatusEnum.WAIT_SIGN
                || ag.getStatus() == AgreementStatusEnum.WAIT_LANDLORD_SIGN
                || ag.getStatus() == AgreementStatusEnum.WAIT_TENANT_SIGN)) {
            return;
        }
        LocalDateTime deadline = ag.getSignDeadline();
        if (deadline == null) return;
        if (deadline.isAfter(LocalDateTime.now())) return;
        // 防旧消息误杀：deadline 被刷新过，则忽略旧消息
        if (msg.getDeadlineEpochMs() != null) {
            long dbDeadlineMs = deadline.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (!msg.getDeadlineEpochMs().equals(dbDeadlineMs)) {
                return;
            }
            boolean ok = agreementService.voidExpiredAgreement(ag.getId(), "签约超时自动作废(MQ)");
            log.info("[AGREEMENT-TIMEOUT] consume agreementId={}, deadline={}, voidOk={}", ag.getId(), deadline, ok);
        }
    }

}
