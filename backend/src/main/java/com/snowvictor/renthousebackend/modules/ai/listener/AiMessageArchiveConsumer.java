package com.snowvictor.renthousebackend.modules.ai.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.ai.dto.AiMessagePersistDTO;
import com.snowvictor.renthousebackend.modules.ai.entity.AiMessage;
import com.snowvictor.renthousebackend.modules.ai.mapper.AiMessageMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * @Author: MoYuan
 * @Date: 2026/2/26
 * @Description: TODO
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiMessageArchiveConsumer {
    private final AiMessageMapper aiMessageMapper;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = MqConstants.AI_MSG_PERSIST_QUEUE,durable = "true"),
            exchange = @Exchange(name = MqConstants.AI_EXCHANGE,type = ExchangeTypes.DIRECT),
            key = MqConstants.AI_MSG_PERSIST_KEY
    ))
    public void onMessage(AiMessagePersistDTO dto){

        try {
            AiMessage entity = new AiMessage();
            entity.setUserId(dto.getUserId());
            entity.setSessionId(dto.getSessionId());
            entity.setMessageUid(dto.getMessageUid());
            entity.setRole(dto.getRole());
            entity.setContentType(dto.getContentType() != null ? dto.getContentType() : "text");
            entity.setContent(dto.getContent());
            entity.setTokensUsed(dto.getTokensUsed());
            entity.setModelName(dto.getModelName());
            entity.setRequestId(dto.getRequestId());
            entity.setFinishReason(dto.getFinishReason());
            aiMessageMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 幂等：唯一键冲突 = 重复消费，视为成功
            log.info("AI message duplicate, skip. uid={}", dto.getMessageUid());
        } catch (Exception e) {
            log.error("AI message persist failed, dto={}", dto, e);
            throw e; // 抛出让 MQ 重试
        }
    }
}
