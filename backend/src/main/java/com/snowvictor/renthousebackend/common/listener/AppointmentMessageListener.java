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
 * @Author: MoYuan
 * @Date: 2026/1/30
 * @Description: 预约消息消费者
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentMessageListener {

    private final SysMessageService sysMessageService;
    private final WsPushService wsPushService;


    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = MqConstants.APPOINTMENT_CREATED_QUEUE, durable = "true"),
            exchange = @Exchange(name = MqConstants.NOTIFY_EXCHANGE, type = ExchangeTypes.TOPIC),
            key = MqConstants.APPOINTMENT_CREATED_ROUTING_KEY
    ))
    public void onMessage(Long messageId){
        //收 MQ → 查库 → WS 推送 → 更新消息状态
        SysMessage msg = sysMessageService.getById(messageId);
        if (msg == null) {
            return;
        }
        //消息已读,不再推送
        if (msg.getIsRead() != null && msg.getIsRead() == 1) {
            return;
        }
        //ws推送
        try {
            wsPushService.pushToUser(msg.getUserId(), msg);
        } catch (Exception e) {
            log.warn("预约WS推送失败, messageId={}", messageId, e);
            return;
        }

        //更新
    }
}
