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
     * 创建预约（显式指定用户ID，供 AI Tool 等非标准上下文调用）
     * @param userId 租客ID
     * @param appointmentCreateDTO 预约参数
     * @return 预约ID
     */
    Long create(Long userId, AppointmentCreateDTO appointmentCreateDTO);

    /**
     * 我的预约分页查询
     * @param queryDTO
     * @return
     */
    Page<AppointmentDetailVO> myPage(AppointmentQueryDTO queryDTO);

    /**
     * 我的预约分页查询（显式指定用户ID，供 AI Tool 等非标准上下文调用）
     * @param userId 用户ID
     * @param queryDTO 查询参数
     * @return 分页结果
     */
    Page<AppointmentDetailVO> myPageByUserId(Long userId, AppointmentQueryDTO queryDTO);

    /**
     * 房东预约分页查询
     * @param queryDTO
     * @return
     */
    Page<AppointmentDetailVO> landlordPage(AppointmentQueryDTO queryDTO);

    /**
     * 房东预约分页查询（显式指定房东ID，供 AI Tool 等非标准上下文调用）
     * @param landlordId 房东ID
     * @param queryDTO 查询参数
     * @return 分页结果
     */
    Page<AppointmentDetailVO> landlordPageByUserId(Long landlordId, AppointmentQueryDTO queryDTO);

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
     * 租客取消预约（显式指定租客ID，供 AI Tool 等非标准上下文调用）
     * @param userId 租客ID
     * @param id     预约ID
     * @param reason 取消原因
     */
    void cancelByTenant(Long userId, Long id, String reason);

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


    // ==================== 过期处理相关 ====================

    /**
     * 自动取消预约（未确认超时）
     * 幂等操作：仅当状态为待确认时才执行
     * @param id     预约ID
     * @param reason 取消原因
     * @return 是否成功
     */
    boolean autoCancelAppointment(Long id, String reason);

    /**
     * 标记爽约（已确认未到场）
     * 幂等操作：仅当状态为已确认时才执行
     * @param id 预约ID
     * @param reason 爽约原因
     * @return 是否成功
     */
    boolean markNoShow(Long id, String reason);

    /**
     * 批量处理过期预约（XXL-JOB 兜底）
     *
     * @param limit 每批处理数量
     * @return 实际处理的数量
     */
    int markExpiredAppointmentsBatch(int limit);

    /**
     * 因房源租出而取消所有待处理预约
     * 当合同生效时调用，取消该房源所有待确认和已确认的预约
     *
     * @param houseId     房源ID
     * @param reason      取消原因
     * @param operatorType 操作方类型（0-系统自动）
     * @return 取消的预约数量
     */
    int cancelAppointmentsByHouseRented(Long houseId, String reason, byte operatorType);
}
