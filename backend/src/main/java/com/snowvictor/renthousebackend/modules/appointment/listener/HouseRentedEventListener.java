package com.snowvictor.renthousebackend.modules.appointment.listener;

import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.house.event.HouseRentedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 房源租出事件监听器
 *
 * <p>监听房源租出事件，取消该房源下的待处理预约。
 *
 * <p>使用 BEFORE_COMMIT 阶段执行，确保：
 * <ul>
 *   <li>预约取消失败时，整个事务回滚</li>
 *   <li>合同生效与预约取消保持原子性</li>
 *   <li>不会出现"合同已生效但预约未取消"的情况</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HouseRentedEventListener {

    private final AppointmentService appointmentService;

    /**
     * 监听房源租出事件，取消该房源下的待处理预约
     *
     * @param event 房源租出事件
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onHouseRented(HouseRentedEvent event) {
        Long houseId = event.getHouseId();
        Long agreementId = event.getAgreementId();
        log.info("[HOUSE-RENTED-EVENT] 开始取消预约: houseId={}, agreementId={}", houseId, agreementId);

        // 调用预约模块的服务方法，取消该房源下的待确认和已确认预约
        int cancelledCount = appointmentService.cancelAppointmentsByHouseRented(
                houseId,
                "房源已租出，预约自动取消",
                (byte) 0  // 系统自动取消
        );

        log.info("[HOUSE-RENTED-EVENT] 预约取消完成: houseId={}, agreementId={}, cancelledCount={}",
                houseId, agreementId, cancelledCount);
    }
}
