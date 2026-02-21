package com.snowvictor.renthousebackend.common.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AgreementMessagePublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publish(Long messageId) {
        rabbitTemplate.convertAndSend(
                MqConstants.NOTIFY_EXCHANGE,
                MqConstants.AGREEMENT_NOTIFY_ROUTING_KEY,
                messageId
        );
    }
}
