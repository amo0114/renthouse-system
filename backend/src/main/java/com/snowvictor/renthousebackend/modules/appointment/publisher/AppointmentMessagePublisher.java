package com.snowvictor.renthousebackend.modules.appointment.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
public class AppointmentMessagePublisher {


    private final RabbitTemplate rabbitTemplate;

    public void publishCreated(Long messageId) {
        rabbitTemplate.convertAndSend(
                MqConstants.NOTIFY_EXCHANGE,
                MqConstants.APPOINTMENT_CREATED_ROUTING_KEY,
                messageId
        );

    }
}
