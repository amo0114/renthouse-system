package com.snowvictor.renthousebackend.modules.ai.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.ai.dto.AiMessagePersistDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * @Author: MoYuan
 * @Date: 2026/2/26
 * @Description: TODO
 */
@Component
@RequiredArgsConstructor
public class AiMessageArchivePublisher {
    private final RabbitTemplate rabbitTemplate;

    public void publish(AiMessagePersistDTO dto){
        rabbitTemplate.convertAndSend(
                MqConstants.AI_EXCHANGE,
                MqConstants.AI_MSG_PERSIST_KEY,
                dto
        );
    }
}
