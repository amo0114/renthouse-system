package com.snowvictor.renthousebackend.modules.agreement.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 合同到期事件
 *
 * <p>当合同到期时由定时任务触发此事件，用于解耦合同服务与账单服务。
 *
 * <p>使用 Spring 事件机制：
 * <ul>
 *   <li>事件在事务提交后执行（@TransactionalEventListener(phase = AFTER_COMMIT)）</li>
 *   <li>账单作废失败不影响合同到期处理的成功</li>
 *   <li>允许最终一致性，账单可以稍后作废</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public class AgreementExpiredEvent extends ApplicationEvent {

    /**
     * 合同ID
     */
    private final Long agreementId;

    /**
     * 房源ID
     */
    private final Long houseId;

    /**
     * 租客ID
     */
    private final Long tenantId;

    /**
     * 房东ID
     */
    private final Long landlordId;

    public AgreementExpiredEvent(Object source, Long agreementId, Long houseId, Long tenantId, Long landlordId) {
        super(source);
        this.agreementId = agreementId;
        this.houseId = houseId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
    }
}
