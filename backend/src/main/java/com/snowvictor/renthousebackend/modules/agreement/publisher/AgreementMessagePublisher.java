package com.snowvictor.renthousebackend.modules.agreement.publisher;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.messaging.BaseMessagePublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 合同消息发布者
 *
 * <p>重构说明：
 * 从 common.publisher 迁移到 modules.agreement.publisher，
 * 保持业务组件在各自模块中，符合模块内聚原则。
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Component
@Slf4j
public class AgreementMessagePublisher extends BaseMessagePublisher {

    private static final String EXCHANGE = MqConstants.NOTIFY_EXCHANGE;
    private static final String ROUTING_KEY = MqConstants.AGREEMENT_NOTIFY_ROUTING_KEY;

    public AgreementMessagePublisher(RabbitTemplate rabbitTemplate) {
        super(rabbitTemplate);
    }

    /**
     * 发布合同消息
     *
     * @param messageId 消息ID
     */
    public void publish(Long messageId) {
        publish(EXCHANGE, ROUTING_KEY, messageId, messageId);
    }
}
