package com.snowvictor.renthousebackend.modules.repair.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 报修消息消费者：收 MQ -> 查库 -> WS 推送
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RepairMessageListener {

    private final SysMessageService sysMessageService;
    private final WsPushService wsPushService;

    @RabbitListener(queues = MqConstants.REPAIR_NOTIFY_QUEUE, containerFactory = "dlqAwareRabbitListenerContainerFactory")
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
        log.debug("报修消息推送完成: messageId={}, userId={}", messageId, msg.getUserId());
    }
}
