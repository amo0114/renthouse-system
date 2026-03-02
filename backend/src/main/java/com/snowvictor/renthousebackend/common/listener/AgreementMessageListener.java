package com.snowvictor.renthousebackend.common.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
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

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = MqConstants.AGREEMENT_NOTIFY_QUEUE, durable = "true"),
            exchange = @Exchange(name = MqConstants.NOTIFY_EXCHANGE, type = ExchangeTypes.TOPIC),
            key = MqConstants.AGREEMENT_NOTIFY_ROUTING_KEY
    ))
    public void onMessage(Long messageId) {
        SysMessage msg = sysMessageService.getById(messageId);
        if (msg == null) {
            return;
        }
        if (msg.getIsRead() != null && msg.getIsRead() == 1) {
            return;
        }
        try {
            wsPushService.pushToUser(msg.getUserId(), msg);
        } catch (Exception e) {
            log.warn("合同WS推送失败, messageId={}", messageId, e);
        }
    }
}
