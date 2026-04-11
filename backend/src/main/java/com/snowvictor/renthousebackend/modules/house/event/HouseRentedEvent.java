package com.snowvictor.renthousebackend.modules.house.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.LocalDate;

/**
 * 房源租出事件
 *
 * <p>当房源被租出时触发此事件，用于解耦合同服务与预约服务的直接依赖。
 *
 * <p>使用场景：
 * <ul>
 *   <li>合同签署生效后，房源状态变为已租出，需要取消该房源下的待处理预约</li>
 * </ul>
 *
 * <p>使用 Spring 事件机制确保事务一致性：
 * <ul>
 *   <li>事件在事务提交前执行（@TransactionalEventListener(phase = BEFORE_COMMIT)）</li>
 *   <li>预约取消失败时，整个事务回滚，合同签署也会回滚</li>
 *   <li>确保合同生效与预约取消保持原子性</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Getter
public class HouseRentedEvent extends ApplicationEvent {

    /**
     * 房源ID
     */
    private final Long houseId;

    /**
     * 合同ID
     */
    private final Long agreementId;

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

    public HouseRentedEvent(Object source, Long houseId, Long agreementId,
                            Long tenantId, Long landlordId, LocalDate startDate) {
        super(source);
        this.houseId = houseId;
        this.agreementId = agreementId;
        this.tenantId = tenantId;
        this.landlordId = landlordId;
        this.startDate = startDate;
    }
}
