package com.snowvictor.renthousebackend.modules.agreement.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 合同消息消费者
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgreementMessageListener {

    private final SysMessageService sysMessageService;
    private final WsPushService wsPushService;

    @RabbitListener(queues = MqConstants.AGREEMENT_NOTIFY_QUEUE, containerFactory = "dlqAwareRabbitListenerContainerFactory")
    public void onMessage(Long messageId) {
        SysMessage msg = sysMessageService.getById(messageId);
        if (msg == null) {
            log.warn("消息不存在，跳过推送: messageId={}", messageId);
            return;
        }
        if (msg.getIsRead() != null && msg.getIsRead() == 1) {
            log.debug("消息已读，跳过推送: messageId={}", messageId);
            return;
        }
        wsPushService.pushToUserOrThrow(msg.getUserId(), "SYS_MESSAGE", msg);
        log.debug("合同消息推送完成: messageId={}, userId={}", messageId, msg.getUserId());
    }
}
