package com.snowvictor.renthousebackend.modules.message.adapter;

import cn.hutool.core.util.IdUtil;
import com.snowvictor.renthousebackend.common.notification.MessageEntity;
import com.snowvictor.renthousebackend.common.notification.MessagePersistenceService;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 系统消息持久化适配器
 *
 * <p>实现 common 层定义的 MessagePersistenceService 接口，
 * 桥接到 modules 层的 SysMessageService 实现。
 *
 * <p>这是依赖倒置原则的典型应用：
 * <ul>
 *   <li>common 层定义接口（抽象）</li>
 *   <li>modules 层提供实现（具体）</li>
 *   <li>通过 Spring 依赖注入解耦</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SysMessagePersistenceAdapter implements MessagePersistenceService {

    private final SysMessageService sysMessageService;

    @Override
    public Long saveMessage(MessageEntity message) {
        if (message == null || message.getUserId() == null) {
            log.warn("消息实体无效，跳过保存");
            return null;
        }

        try {
            SysMessage sysMessage = new SysMessage();
            sysMessage.setId(message.getId() != null ? message.getId() : IdUtil.getSnowflakeNextId());
            sysMessage.setUserId(message.getUserId());
            sysMessage.setTitle(message.getTitle());
            sysMessage.setContent(message.getContent());
            sysMessage.setType(parseMessageType(message.getType()));
            sysMessage.setBizType(message.getBizType());
            sysMessage.setBizId(message.getBizId());
            sysMessage.setIsRead(message.getIsRead() != null ? message.getIsRead() : (byte) 0);

            boolean saved = sysMessageService.save(sysMessage);
            if (!saved) {
                log.warn("消息保存失败: userId={}, title={}", message.getUserId(), message.getTitle());
                return null;
            }

            log.debug("消息已保存: id={}, userId={}, type={}", sysMessage.getId(), message.getUserId(), message.getType());
            return sysMessage.getId();

        } catch (Exception e) {
            log.error("消息保存异常: userId={}, title={}", message.getUserId(), message.getTitle(), e);
            return null;
        }
    }

    @Override
    public boolean existsMessage(Long userId, String bizType, Long bizId) {
        if (userId == null || bizType == null || bizId == null) {
            return false;
        }

        try {
            long count = sysMessageService.lambdaQuery()
                    .eq(SysMessage::getUserId, userId)
                    .eq(SysMessage::getBizType, bizType)
                    .eq(SysMessage::getBizId, bizId)
                    .count();
            return count > 0;
        } catch (Exception e) {
            log.error("检查消息存在性异常: userId={}, bizType={}, bizId={}", userId, bizType, bizId, e);
            return false;
        }
    }

    /**
     * 解析消息类型字符串为枚举
     *
     * @param type 消息类型字符串
     * @return 消息类型枚举，解析失败返回 SYSTEM
     */
    private MessageTypeEnum parseMessageType(String type) {
        if (type == null || type.isBlank()) {
            return MessageTypeEnum.SYSTEM;
        }

        try {
            return MessageTypeEnum.valueOf(type);
        } catch (IllegalArgumentException e) {
            log.warn("未知的消息类型: {}, 使用 SYSTEM 作为默认值", type);
            return MessageTypeEnum.SYSTEM;
        }
    }
}
