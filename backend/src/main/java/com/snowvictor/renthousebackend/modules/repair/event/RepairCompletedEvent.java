package com.snowvictor.renthousebackend.modules.repair.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.math.BigDecimal;

/**
 * 报修工单完成事件
 *
 * <p>当报修工单完成时触发此事件，用于解耦报修服务与账单服务的直接依赖。
 *
 * <p>使用场景：
 * <ul>
 *   <li>报修完成且费用由租客承担时，创建维修账单</li>
 * </ul>
 *
 * <p>使用 Spring 事件机制确保事务一致性：
 * <ul>
 *   <li>事件在事务提交前执行（@TransactionalEventListener(phase = BEFORE_COMMIT)）</li>
 *   <li>账单创建失败时，整个事务回滚，报修完成也会回滚</li>
 *   <li>确保报修完成与账单创建保持原子性</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public class RepairCompletedEvent extends ApplicationEvent {

    /**
     * 报修工单ID
     */
    private final Long repairOrderId;

    /**
     * 合同ID
     */
    private final Long agreementId;

    /**
     * 房源ID
     */
    private final Long houseId;

    /**
     * 报修人ID（租客）
     */
    private final Long tenantId;

    /**
     * 房东ID
     */
    private final Long landlordId;

    /**
     * 租客承担的金额（若为 null 或 <= 0 则不创建账单）
     */
    private final BigDecimal tenantAmount;

    /**
     * 报修标题（用于账单备注）
     */
    private final String repairTitle;

    public RepairCompletedEvent(Object source, Long repairOrderId, Long agreementId, Long houseId,
                                Long tenantId, Long landlordId, BigDecimal tenantAmount, String repairTitle) {
        super(source);
        this.repairOrderId = repairOrderId;
        this.agreementId = agreementId;
        this.houseId = houseId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
        this.tenantAmount = tenantAmount;
        this.repairTitle = repairTitle;
    }
}
