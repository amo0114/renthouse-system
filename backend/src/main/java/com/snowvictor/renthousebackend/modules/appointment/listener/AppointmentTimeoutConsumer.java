package com.snowvictor.renthousebackend.modules.appointment.listener;

import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentTimeoutMsg;
import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 预约超时消息消费者
 * 处理预约过期自动取消/爽约逻辑
 *
 * <p>处理场景：
 * <ul>
 *   <li>CANCEL: 预约未确认，到达预约开始时间后自动取消</li>
 *   <li>NO_SHOW: 预约已确认，到达预约结束时间后标记爽约</li>
 * </ul>
 *
 * @author MoYuan
 * @date 2026/02/21
 * @see com.snowvictor.renthousebackend.common.publisher.AppointmentTimeoutProducer
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentTimeoutConsumer {

    /**
     * 过期类型：未确认自动取消
     */
    private static final String EXPIRE_TYPE_CANCEL = "CANCEL";

    /**
     * 过期类型：已确认爽约
     */
    private static final String EXPIRE_TYPE_NO_SHOW = "NO_SHOW";

    private final AppointmentService appointmentService;

    /**
     * 消费预约超时消息
     *
     * <p>处理逻辑：
     * <ol>
     *   <li>校验预约是否存在、未删除</li>
     *   <li>校验预约状态是否符合预期（CANCEL 需待确认，NO_SHOW 需已确认）</li>
     *   <li>校验截止时间未被刷新（防旧消息误杀）</li>
     *   <li>执行状态更新</li>
     * </ol>
     */
    @RabbitListener(queues = MqConstants.APPOINTMENT_TIMEOUT_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void onTimeout(AppointmentTimeoutMsg msg) {
        if (msg == null || msg.getAppointmentId() == null) {
            return;
        }

        // 1. 查询预约
        Appointment appointment = appointmentService.getById(msg.getAppointmentId());
        if (appointment == null || (appointment.getIsDeleted() != null && appointment.getIsDeleted() == 1)) {
            log.debug("[APPOINTMENT-TIMEOUT] 预约不存在或已删除, appointmentId={}", msg.getAppointmentId());
            return;
        }

        // 2. 根据过期类型校验状态
        String expireType = msg.getExpireType();
        LocalDateTime deadline = EXPIRE_TYPE_NO_SHOW.equals(expireType)
                ? appointment.getAppointEnd()
                : appointment.getAppointStart();

        if (deadline == null) {
            log.warn("[APPOINTMENT-TIMEOUT] 预约截止时间为空, appointmentId={}", msg.getAppointmentId());
            return;
        }

        // 3. 校验状态是否仍符合处理条件
        boolean shouldProcess = checkStatus(appointment, expireType);
        if (!shouldProcess) {
            log.debug("[APPOINTMENT-TIMEOUT] 预约状态已变更，跳过, appointmentId={}, status={}, expireType={}",
                    msg.getAppointmentId(), appointment.getStatus(), expireType);
            return;
        }

        // 4. 防旧消息误杀：deadline 被刷新过，则忽略旧消息
        if (msg.getDeadlineEpochMs() != null) {
            long dbDeadlineMs = deadline.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (!msg.getDeadlineEpochMs().equals(dbDeadlineMs)) {
                log.debug("[APPOINTMENT-TIMEOUT] 截止时间已刷新，忽略旧消息, appointmentId={}", msg.getAppointmentId());
                return;
            }
        }

        // 5. 执行状态更新
        boolean success = doExpire(appointment, expireType);
        log.info("[APPOINTMENT-TIMEOUT] 消费完成, appointmentId={}, expireType={}, success={}",
                msg.getAppointmentId(), expireType, success);
    }

    /**
     * 校验预约状态是否符合过期处理条件
     */
    private boolean checkStatus(Appointment appointment, String expireType) {
        AppointmentStatusEnum status = appointment.getStatus();
        if (status == null) {
            return false;
        }

        if (EXPIRE_TYPE_CANCEL.equals(expireType)) {
            // 未确认自动取消：状态需为待确认
            return status == AppointmentStatusEnum.WAIT_CONFIRM;
        } else if (EXPIRE_TYPE_NO_SHOW.equals(expireType)) {
            // 已确认爽约：状态需为已确认
            return status == AppointmentStatusEnum.CONFIRMED;
        }
        return false;
    }

    /**
     * 执行过期处理
     */
    private boolean doExpire(Appointment appointment, String expireType) {
        if (EXPIRE_TYPE_CANCEL.equals(expireType)) {
            return appointmentService.autoCancelAppointment(
                    appointment.getId(),
                    "预约超时未确认，系统自动取消(MQ)"
            );
        } else if (EXPIRE_TYPE_NO_SHOW.equals(expireType)) {
            return appointmentService.markNoShow(
                    appointment.getId(),
                    "预约超时未到场，系统标记爽约(MQ)"
            );
        }
        return false;
    }
}
