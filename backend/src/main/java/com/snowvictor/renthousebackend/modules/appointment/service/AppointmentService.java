package com.snowvictor.renthousebackend.modules.appointment.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentCreateDTO;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminAppointmentPageQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;

/**
 * <p>
 * 预约看房表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface AppointmentService extends IService<Appointment> {

    /**
     * 创建预约
     * @param appointmentCreateDTO
     * @return
     */
    Long create(AppointmentCreateDTO appointmentCreateDTO);

    /**
     * 我的预约分页查询
     * @param queryDTO
     * @return
     */
    Page<AppointmentDetailVO> myPage(AppointmentQueryDTO queryDTO);

    /**
     * 房东预约分页查询
     * @param queryDTO
     * @return
     */
    Page<AppointmentDetailVO> landlordPage(AppointmentQueryDTO queryDTO);

    /**
     * 获取预约详情
     * @param id 预约ID
     * @return
     */
    AppointmentDetailVO getDetail(Long id);

    /**
     * 管理端预约详情
     * @param id 预约ID
     * @return
     */
    AppointmentDetailVO getDetailForAdmin(Long id);

    /**
     * 管理端预约分页查询
     * @param queryDTO
     * @return
     */
    Page<AppointmentDetailVO> adminPage(AdminAppointmentPageQueryDTO queryDTO);

    /**
     * 租客取消预约
     * @param id
     * @param reason
     */
    void cancelByTenant(Long id, String reason);

    /**
     * 房东取消预约
     * @param id
     * @param reason
     */
    void cancelByLandlord(Long id, String reason);

    /**
     * 房东确认预约
     * @param id
     */
    void confirm(Long id);

    /**
     * 房东完成预约
     * @param id
     */
    void complete(Long id);
}
