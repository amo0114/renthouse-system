package com.snowvictor.renthousebackend.modules.agreement.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 合同签署完成事件
 *
 * <p>当房东签署合同后触发此事件，用于解耦合同服务与账单服务的直接依赖。
 *
 * <p>使用 Spring 事件机制确保事务一致性：
 * <ul>
 *   <li>事件在事务提交前执行（@TransactionalEventListener(phase = BEFORE_COMMIT)）</li>
 *   <li>账单创建失败时，整个事务回滚，合同签署也会回滚</li>
 *   <li>确保合同生效与账单创建保持原子性，不会出现"合同已生效但账单缺失"的情况</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-27
 */
@Getter
public class AgreementSignedEvent extends ApplicationEvent {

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
     * 合同开始日期
     */
    private final LocalDate startDate;

    /**
     * 付款方式（如 y1f3 表示押一付三）
     */
    private final String payMethod;

    /**
     * 押金金额
     */
    private final java.math.BigDecimal depositMoney;

    /**
     * 月租金
     */
    private final java.math.BigDecimal rentMoney;

    public AgreementSignedEvent(Object source, Long agreementId, Long houseId, Long tenantId,
                                Long landlordId, LocalDate startDate, String payMethod,
                                BigDecimal depositMoney, BigDecimal rentMoney) {
        super(source);
        this.agreementId = agreementId;
        this.houseId = houseId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
        this.startDate = startDate;
        this.payMethod = payMethod;
        this.depositMoney = depositMoney;
        this.rentMoney = rentMoney;
    }
}
