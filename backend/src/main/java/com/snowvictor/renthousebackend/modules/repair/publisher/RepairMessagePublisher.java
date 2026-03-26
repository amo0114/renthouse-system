package com.snowvictor.renthousebackend.modules.repair.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RepairMessagePublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishCreated(Long messageId) {
        rabbitTemplate.convertAndSend(
                MqConstants.NOTIFY_EXCHANGE,
                MqConstants.REPAIR_NOTIFY_ROUTING_KEY,
                messageId
        );
    }
}
