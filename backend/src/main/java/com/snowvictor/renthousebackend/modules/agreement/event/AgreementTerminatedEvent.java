package com.snowvictor.renthousebackend.modules.agreement.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.LocalDate;

/**
 * 合同终止/解约事件
 *
 * <p>当合同解约或终止时触发此事件，用于解耦合同服务与账单服务的直接依赖。
 *
 * <p>使用 Spring 事件机制确保事务一致性：
 * <ul>
 *   <li>事件在事务提交后执行（@TransactionalEventListener(phase = AFTER_COMMIT)）</li>
 *   <li>账单作废失败不影响合同解约的成功</li>
 *   <li>允许最终一致性，账单可以稍后作废</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public class AgreementTerminatedEvent extends ApplicationEvent {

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

    /**
     * 合同结束日期
     */
    private final LocalDate endDate;

    /**
     * 终止原因
     */
    private final String terminateReason;

    public AgreementTerminatedEvent(Object source, Long agreementId, Long houseId, Long tenantId,
                                    Long landlordId, LocalDate endDate, String terminateReason) {
        super(source);
        this.agreementId = agreementId;
        this.houseId = houseId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
        this.endDate = endDate;
        this.terminateReason = terminateReason;
    }
}
