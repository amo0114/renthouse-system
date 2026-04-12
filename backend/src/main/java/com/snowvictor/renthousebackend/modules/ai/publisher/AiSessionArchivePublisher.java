package com.snowvictor.renthousebackend.modules.ai.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.ai.dto.AiSessionUpsertDTO;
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
public class AiSessionArchivePublisher {
    private final RabbitTemplate rabbitTemplate;

    public void publish(AiSessionUpsertDTO dto){
        rabbitTemplate.convertAndSend(
                MqConstants.AI_EXCHANGE,
                MqConstants.AI_SESSION_UPSERT_KEY,
                dto
        );
    }
}
