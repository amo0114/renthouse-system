package com.snowvictor.renthousebackend.modules.ai.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.ai.dto.AiSessionUpsertDTO;
import com.snowvictor.renthousebackend.modules.ai.entity.AiConversation;
import com.snowvictor.renthousebackend.modules.ai.mapper.AiConversationMapper;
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
public class AiSessionArchiveConsumer {
    private final AiConversationMapper aiConversationMapper;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = MqConstants.AI_SESSION_UPSERT_QUEUE, durable = "true"),
            exchange = @Exchange(name = MqConstants.AI_EXCHANGE, type = ExchangeTypes.DIRECT),
            key = MqConstants.AI_SESSION_UPSERT_KEY
    ))
    public void onMessage(AiSessionUpsertDTO dto) {
        try {
            // 先查是否已存在
            LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<AiConversation>()
                    .eq(AiConversation::getUserId, dto.getUserId())
                    .eq(AiConversation::getSessionId, dto.getSessionId());
            AiConversation existing = aiConversationMapper.selectOne(wrapper);
            if (existing == null) {
                // INSERT
                AiConversation entity = new AiConversation();
                entity.setUserId(dto.getUserId());
                entity.setSessionId(dto.getSessionId());
                entity.setTitle(dto.getTitle());
                entity.setLastPreview(dto.getLastPreview());
                entity.setMsgCount(dto.getMsgCount());
                entity.setLastActiveAt(dto.getLastActiveAt());
                aiConversationMapper.insert(entity);
            } else {
                // UPDATE（只更新变化字段）
                LambdaUpdateWrapper<AiConversation> update = new LambdaUpdateWrapper<AiConversation>()
                        .eq(AiConversation::getId, existing.getId())
                        .set(AiConversation::getTitle, dto.getTitle())
                        .set(AiConversation::getLastPreview, dto.getLastPreview())
                        .set(AiConversation::getMsgCount, dto.getMsgCount())
                        .set(AiConversation::getLastActiveAt, dto.getLastActiveAt());
                if (dto.getDeleted() != null) {
                    update.set(AiConversation::getIsDeleted, dto.getDeleted() ? (byte) 1 : (byte) 0);
                }
                aiConversationMapper.update(null, update);
            }
        } catch (DuplicateKeyException e) {
            log.info("AI session upsert duplicate, skip. userId={}, sessionId={}", dto.getUserId(), dto.getSessionId());
        } catch (Exception e) {
            log.error("AI session upsert failed, dto={}", dto, e);
            throw e;
        }
    }
}
