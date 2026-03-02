package com.snowvictor.renthousebackend.modules.appointment.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 预约超时消息 DTO
 * 用于 MQ 延迟消息传递预约超时信息
 *
 * @author MoYuan
 * @date 2026/02/21
 */
@Getter
@Setter
public class AppointmentTimeoutMsg {

    /**
     * 预约ID
     */
    private Long appointmentId;

    /**
     * 过期类型：CANCEL - 未确认自动取消，NO_SHOW - 已确认未到场爽约
     */
    private String expireType;

    /**
     * 截止时间戳（毫秒），用于防旧消息误杀
     */
    private Long deadlineEpochMs;
}
