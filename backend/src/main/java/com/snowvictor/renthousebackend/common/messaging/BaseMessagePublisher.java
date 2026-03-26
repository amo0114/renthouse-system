package com.snowvictor.renthousebackend.common.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * 消息发布基类
 *
 * <p>提供消息发布的通用能力，供各业务模块的 Publisher 继承使用。
 *
 * <p>设计原则：
 * <ul>
 *   <li>common 层提供基础设施能力</li>
 *   <li>业务 Publisher 放在各自模块中</li>
 *   <li>通过继承复用发布逻辑</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Slf4j
@RequiredArgsConstructor
public abstract class BaseMessagePublisher {

    protected final RabbitTemplate rabbitTemplate;

    /**
     * 发布消息到指定交换机和路由键
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param message 消息体
     */
    protected void publish(String exchange, String routingKey, Object message) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message);
            log.debug("消息已发布: exchange={}, routingKey={}", exchange, routingKey);
        } catch (Exception e) {
            log.error("消息发布失败: exchange={}, routingKey={}", exchange, routingKey, e);
            throw e;
        }
    }

    /**
     * 发布消息（带消息ID日志）
     *
     * @param exchange 交换机名称
     * @param routingKey 路由键
     * @param message 消息体
     * @param messageId 消息ID（用于日志）
     */
    protected void publish(String exchange, String routingKey, Object message, Long messageId) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message);
            log.debug("消息已发布: exchange={}, routingKey={}, messageId={}", exchange, routingKey, messageId);
        } catch (Exception e) {
            log.error("消息发布失败: exchange={}, routingKey={}, messageId={}", exchange, routingKey, messageId, e);
            throw e;
        }
    }
}
