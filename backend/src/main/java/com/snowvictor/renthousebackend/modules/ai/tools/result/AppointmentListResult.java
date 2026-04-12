package com.snowvictor.renthousebackend.modules.ai.tools.result;

import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;
import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;

import java.util.List;

/**
 * 预约列表结果（精简版）
 */
public record AppointmentListResult(
        Integer pageNo,
        Integer pageSize,
        Long total,
        Boolean hasMore,
        List<AppointmentItem> list
) {
    public record AppointmentItem(
            Long id,
            String appointNo,
            Long houseId,
            String houseTitle,
            String appointDate,
            String appointTime,
            Integer status,
            String statusName,
            String contactName
    ) {}

    public static AppointmentItem from(AppointmentDetailVO vo) {
        return new AppointmentItem(
                vo.getId(),
                vo.getAppointNo(),
                vo.getHouseId(),
                vo.getHouseTitle(),
                vo.getAppointDate(),
                appointTime(vo),
                vo.getStatus(),
                statusName(vo.getStatus()),
                vo.getContactName()
        );
    }

    private static String appointTime(AppointmentDetailVO vo) {
        if (vo.getAppointTime() != null && !vo.getAppointTime().isBlank()) {
            return vo.getAppointTime();
        }
        String start = vo.getAppointStart() != null ? vo.getAppointStart() : "";
        String end = vo.getAppointEnd() != null ? vo.getAppointEnd() : "";
        if (start.isBlank() && end.isBlank()) {
            return "";
        }
        return start + "-" + end;
    }

    private static String statusName(Integer status) {
        if (status == null) {
            return "未知";
        }
        AppointmentStatusEnum statusEnum = AppointmentStatusEnum.fromCode(status);
        return statusEnum != null ? statusEnum.getName() : "未知";
    }
}
