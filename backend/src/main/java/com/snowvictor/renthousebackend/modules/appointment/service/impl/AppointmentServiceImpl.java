package com.snowvictor.renthousebackend.modules.appointment.service.impl;

import cn.hutool.core.util.IdUtil;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.modules.appointment.publisher.AppointmentMessagePublisher;
import com.snowvictor.renthousebackend.modules.appointment.publisher.AppointmentTimeoutProducer;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminAppointmentPageQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentCreateDTO;
import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;
import com.snowvictor.renthousebackend.modules.appointment.mapper.AppointmentMapper;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 预约看房表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AppointmentServiceImpl extends ServiceImpl<AppointmentMapper, Appointment> implements AppointmentService {

    private final HouseService houseService;
    private final AppointmentMapper appointmentMapper;
    private final NotificationAppService notificationAppService;
    private final AppointmentMessagePublisher appointmentMessagePublisher;
    private final AppointmentTimeoutProducer appointmentTimeoutProducer;

    private static final String BIZ_TYPE_APPOINTMENT_CREATED = "APPOINTMENT_CREATED";
    private static final String BIZ_TYPE_APPOINTMENT_TENANT_CANCELLED = "APPOINTMENT_TENANT_CANCELLED";
    private static final String BIZ_TYPE_APPOINTMENT_LANDLORD_CANCELLED = "APPOINTMENT_LANDLORD_CANCELLED";
    private static final String BIZ_TYPE_APPOINTMENT_CONFIRMED = "APPOINTMENT_CONFIRMED";
    private static final String BIZ_TYPE_APPOINTMENT_COMPLETED = "APPOINTMENT_COMPLETED";
    private static final String BIZ_TYPE_APPOINTMENT_AUTO_CANCELLED = "APPOINTMENT_AUTO_CANCELLED";
    private static final String BIZ_TYPE_APPOINTMENT_NO_SHOW = "APPOINTMENT_NO_SHOW";
    private static final String BIZ_TYPE_APPOINTMENT_HOUSE_RENTED = "APPOINTMENT_HOUSE_RENTED";


    /**
     * 预约看房
     * @param appointmentCreateDTO 预约信息
     * @return 预约成功id
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AppointmentCreateDTO appointmentCreateDTO) {
        return create(UserContext.getUserId(), appointmentCreateDTO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(Long userId, AppointmentCreateDTO appointmentCreateDTO) {
        // 1. 参数校验
        validateTimeSlotCode(appointmentCreateDTO.getTimeSlotCode());

        // 2. 校验房源存在 & 可预约
        Long houseId = appointmentCreateDTO.getHouseId();
        House house = houseService.lambdaQuery()
                .select(House::getId, House::getStatus, House::getLandlordId)
                .eq(House::getId, houseId)
                .eq(House::getIsDeleted, 0)
                .one();

        if (house == null) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }

        // 校验房源状态
        validateHouseStatus(house.getStatus());

        // 不能预约自己的房源
        if (userId != null && userId.equals(house.getLandlordId())) {
            throw new BusinessException(ResultCode.APPOINTMENT_SELF_HOUSE);
        }

        // 3. 校验并解析时间
        TimeRange timeRange = validateAndParseTime(appointmentCreateDTO);

        // 3.1 校验该时段是否已被占用（待确认/已确认）
        long conflictCount = this.lambdaQuery()
                .eq(Appointment::getHouseId, houseId)
                .eq(Appointment::getAppointDate, timeRange.getDate())
                .eq(Appointment::getTimeSlotCode, appointmentCreateDTO.getTimeSlotCode())
                .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                .count();
        if (conflictCount > 0) {
            throw new BusinessException(ResultCode.APPOINTMENT_TIME_CONFLICT);
        }

        // 4. 构建 Appointment 实体
        String slotText = appointmentCreateDTO.getTimeSlotText() == null ? "" : appointmentCreateDTO.getTimeSlotText();
        String appointTimeText = String.format("%s (%s-%s)",
                slotText,
                appointmentCreateDTO.getAppointStart(),
                appointmentCreateDTO.getAppointEnd());

        Appointment ap = new Appointment()
                .setAppointNo(generateAppointmentNo())
                .setHouseId(houseId)
                .setUserId(userId)
                .setLandlordId(house.getLandlordId())
                .setAppointDate(timeRange.getDate())
                .setAppointStart(timeRange.getStartDateTime())
                .setAppointEnd(timeRange.getEndDateTime())
                .setTimeSlotCode(appointmentCreateDTO.getTimeSlotCode())
                .setTimeSlotText(appointmentCreateDTO.getTimeSlotText())
                .setAppointTime(appointTimeText)
                .setContactName(appointmentCreateDTO.getContactName())
                .setContactPhone(appointmentCreateDTO.getContactPhone())
                .setMessage(appointmentCreateDTO.getMessage())
                .setStatus(AppointmentStatusEnum.WAIT_CONFIRM);

        // 5. insert（唯一索引冲突 -> 该时段已被预约）
        try {
            boolean ok = this.save(ap);
            if (!ok) {
                throw new BusinessException(ResultCode.DB_INSERT_FAILED);
            }
        } catch (DuplicateKeyException e) {
            // 对应 uk_house_date_slot_active
            throw new BusinessException(ResultCode.APPOINTMENT_TIME_CONFLICT);
        }

        // 6. 发送消息给房东
        String content = String.format("租客 %s 预约了 %s %s",
                appointmentCreateDTO.getContactName(),
                timeRange.getDate(),
                appointTimeText);
        sendAppointmentMessage(
                house.getLandlordId(),
                BIZ_TYPE_APPOINTMENT_CREATED,
                "新的预约看房",
                content,
                ap.getId()
        );

        // 7. 发送延迟消息：预约开始时间检查是否已确认（未确认自动取消）
        appointmentTimeoutProducer.sendTimeoutCheckAfterCommit(
                ap.getId(),
                timeRange.getStartDateTime(),
                "CANCEL"
        );

        // 8. 返回 id
        return ap.getId();
    }

    @Override
    public Page<AppointmentDetailVO> myPage(AppointmentQueryDTO queryDTO) {
        return myPageByUserId(UserContext.getRequiredUserId(), queryDTO);
    }

    @Override
    public Page<AppointmentDetailVO> myPageByUserId(Long userId, AppointmentQueryDTO queryDTO) {
        if (queryDTO == null) {
            queryDTO = new AppointmentQueryDTO();
        }

        AppointmentStatusEnum statusEnum = null;
        if (queryDTO.getStatus() != null) {
            statusEnum = AppointmentStatusEnum.fromCode(queryDTO.getStatus());
        }

        // 1. 分页查询预约记录
        Page<Appointment> page = this.lambdaQuery()
                .eq(Appointment::getUserId, userId)
                .eq(statusEnum != null, Appointment::getStatus, statusEnum)
                .orderByDesc(Appointment::getCreateTime)
                .page(queryDTO.toPage());

        return buildDetailPage(page);
    }

    /**
     * 房东预约分页查询
     * @param queryDTO 查询条件
     * @return 房东预约分页数据
     */
    @Override
    public Page<AppointmentDetailVO> landlordPage(AppointmentQueryDTO queryDTO) {
        return landlordPageByUserId(UserContext.getRequiredUserId(), queryDTO);
    }

    @Override
    public Page<AppointmentDetailVO> landlordPageByUserId(Long landlordId, AppointmentQueryDTO queryDTO) {
        if (queryDTO == null) {
            queryDTO = new AppointmentQueryDTO();
        }

        AppointmentStatusEnum statusEnum = null;
        if (queryDTO.getStatus() != null) {
            statusEnum = AppointmentStatusEnum.fromCode(queryDTO.getStatus());
        }

        Page<Appointment> page = this.lambdaQuery()
                .eq(Appointment::getLandlordId, landlordId)
                .eq(statusEnum != null, Appointment::getStatus, statusEnum)
                .orderByDesc(Appointment::getCreateTime)
                .page(queryDTO.toPage());

        return buildDetailPage(page);
    }

    /**
     * 预约详情（租客或房东可查看）
     * @param id 预约ID
     * @return 预约详情
     */
    @Override
    public AppointmentDetailVO getDetail(Long id) {
        Long userId = UserContext.getRequiredUserId();

        // 1. 查询预约
        Appointment appointment = getAppointmentOrThrow(id);

        // 2. 校验权限（租客本人或房东本人）
        validateViewPermission(appointment, userId);

        // 3. 构建详情VO
        return buildDetailVO(appointment);
    }

    /**
     * 管理端预约详情
     * @param id 预约ID
     * @return 预约详情
     */
    @Override
    public AppointmentDetailVO getDetailForAdmin(Long id) {
        Appointment appointment = getAppointmentOrThrow(id);
        return buildDetailVO(appointment);
    }

    /**
     * 管理端预约分页查询
     * @param queryDTO 查询条件
     * @return 管理端预约分页数据
     */
    @Override
    public Page<AppointmentDetailVO> adminPage(AdminAppointmentPageQueryDTO queryDTO) {
        AppointmentStatusEnum statusEnum = null;
        if (queryDTO.getStatus() != null) {
            statusEnum = AppointmentStatusEnum.fromCode(queryDTO.getStatus());
            if (statusEnum == null) {
                throw new BusinessException(ResultCode.PARAM_RANGE_ERROR);
            }
        }

        LocalDate appointDate = null;
        if (StringUtils.hasText(queryDTO.getAppointDate())) {
            try {
                appointDate = LocalDate.parse(queryDTO.getAppointDate());
            } catch (Exception e) {
                throw new BusinessException(ResultCode.PARAM_FORMAT_ERROR);
            }
        }

        Page<Appointment> page = this.lambdaQuery()
                .eq(queryDTO.getHouseId() != null, Appointment::getHouseId, queryDTO.getHouseId())
                .eq(queryDTO.getLandlordId() != null, Appointment::getLandlordId, queryDTO.getLandlordId())
                .eq(StringUtils.hasText(queryDTO.getContactPhone()), Appointment::getContactPhone, queryDTO.getContactPhone())
                .eq(appointDate != null, Appointment::getAppointDate, appointDate)
                .eq(statusEnum != null, Appointment::getStatus, statusEnum)
                .like(StringUtils.hasText(queryDTO.getAppointNo()), Appointment::getAppointNo, queryDTO.getAppointNo())
                .orderByDesc(Appointment::getCreateTime)
                .page(queryDTO.toPage());

        return buildDetailPage(page);
    }

    /**
     * 租客取消预约（看房前2小时限制）
     * @param id 预约ID
     * @param reason 取消原因
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByTenant(Long id, String reason) {
        cancelByTenant(UserContext.getRequiredUserId(), id, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByTenant(Long userId, Long id, String reason) {
        Appointment appointment = getAppointmentOrThrow(id);

        // 校验权限
        validateTenantPermission(appointment, userId);

        // 校验状态
        validateStatusForOperation(appointment.getStatus(),
                AppointmentStatusEnum.WAIT_CONFIRM,
                AppointmentStatusEnum.CONFIRMED);

        // 校验时间限制（看房前2小时）
        if (appointment.getAppointStart() != null) {
            LocalDateTime limitTime = appointment.getAppointStart().minusHours(2);
            if (LocalDateTime.now().isAfter(limitTime)) {
                throw new BusinessException(ResultCode.APPOINTMENT_CANCEL_LIMIT);
            }
        }

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(Appointment::getId, id)
                .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                .set(Appointment::getStatus, AppointmentStatusEnum.CANCELLED)
                .set(Appointment::getCancelReason, reason)
                .set(Appointment::getCancelBy, (byte) 1)
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.APPOINTMENT_STATUS_NOT_ALLOWED, "预约状态已变更，请刷新后重试");
        }

        // 发送消息给房东
        String timeText = formatAppointmentTimeForDisplay(appointment);
        String content = String.format("租客 %s 取消了 %s 的看房预约",
                appointment.getContactName(),
                timeText);
        sendAppointmentMessage(
                appointment.getLandlordId(),
                BIZ_TYPE_APPOINTMENT_TENANT_CANCELLED,
                "租客取消看房",
                content,
                appointment.getId()
        );
    }

    /**
     * 房东取消预约
     * @param id 预约ID
     * @param reason 取消原因
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByLandlord(Long id, String reason) {
        Long userId = UserContext.getRequiredUserId();
        Appointment appointment = getAppointmentOrThrow(id);

        // 校验权限
        validateLandlordPermission(appointment, userId);

        // 校验状态
        validateStatusForOperation(appointment.getStatus(),
                AppointmentStatusEnum.WAIT_CONFIRM,
                AppointmentStatusEnum.CONFIRMED);

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(Appointment::getId, id)
                .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                .set(Appointment::getStatus, AppointmentStatusEnum.CANCELLED)
                .set(Appointment::getCancelReason, reason)
                .set(Appointment::getCancelBy, (byte) 2)
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.APPOINTMENT_STATUS_NOT_ALLOWED, "预约状态已变更，请刷新后重试");
        }

        // 发送消息给租客
        String timeText = formatAppointmentTimeForDisplay(appointment);
        String content = String.format("很抱歉，房东取消了 %s 的看房预约", timeText);
        if (StringUtils.hasText(reason)) {
            content += "，原因：" + reason;
        }
        sendAppointmentMessage(
                appointment.getUserId(),
                BIZ_TYPE_APPOINTMENT_LANDLORD_CANCELLED,
                "房东取消看房",
                content,
                appointment.getId()
        );
    }

    /**
     * 房东确认预约
     * @param id 预约ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id) {
        Long userId = UserContext.getRequiredUserId();
        Appointment appointment = getAppointmentOrThrow(id);

        // 校验权限
        validateLandlordPermission(appointment, userId);

        // 校验状态
        validateStatusForOperation(appointment.getStatus(),
                AppointmentStatusEnum.WAIT_CONFIRM);

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(Appointment::getId, id)
                .eq(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM)
                .set(Appointment::getStatus, AppointmentStatusEnum.CONFIRMED)
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.APPOINTMENT_STATUS_NOT_ALLOWED, "预约状态已变更，请刷新后重试");
        }

        // 发送消息给租客
        String timeText = formatAppointmentTimeForDisplay(appointment);
        String content = String.format("房东已确认您 %s 的看房预约，请准时到达", timeText);
        sendAppointmentMessage(
                appointment.getUserId(),
                BIZ_TYPE_APPOINTMENT_CONFIRMED,
                "看房预约已确认",
                content,
                appointment.getId()
        );

        // 发送延迟消息：预约结束时间检查是否已完成（未完成标记爽约）
        if (appointment.getAppointEnd() != null) {
            appointmentTimeoutProducer.sendTimeoutCheckAfterCommit(
                    appointment.getId(),
                    appointment.getAppointEnd(),
                    "NO_SHOW"
            );
        }
    }

    /**
     * 房东完成预约
     * @param id 预约ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long id) {
        Long userId = UserContext.getRequiredUserId();
        Appointment appointment = getAppointmentOrThrow(id);

        // 校验权限
        validateLandlordPermission(appointment, userId);

        // 校验状态
        validateStatusForOperation(appointment.getStatus(),
                AppointmentStatusEnum.CONFIRMED);

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(Appointment::getId, id)
                .eq(Appointment::getStatus, AppointmentStatusEnum.CONFIRMED)
                .set(Appointment::getStatus, AppointmentStatusEnum.COMPLETED)
                .set(Appointment::getCompleteTime, LocalDateTime.now())
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.APPOINTMENT_STATUS_NOT_ALLOWED, "预约状态已变更，请刷新后重试");
        }

        // 发送消息给租客（可选）
        String content = "您的看房已完成，感谢您的光临！如有意向，请尽快联系房东";
        sendAppointmentMessage(
                appointment.getUserId(),
                BIZ_TYPE_APPOINTMENT_COMPLETED,
                "看房已完成",
                content,
                appointment.getId()
        );
    }

    /**
     * 自动取消预约（未确认超时）
     * 幂等操作：仅当状态为待确认时才执行
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean autoCancelAppointment(Long id, String reason) {
        if (id == null) {
            return false;
        }

        Appointment appointment = this.lambdaQuery()
                .select(Appointment::getId, Appointment::getUserId, Appointment::getLandlordId,
                        Appointment::getContactName, Appointment::getAppointDate,
                        Appointment::getAppointStart, Appointment::getAppointEnd, Appointment::getTimeSlotText)
                .eq(Appointment::getId, id)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .one();
        if (appointment == null) {
            return false;
        }

        boolean updated = this.lambdaUpdate()
                .eq(Appointment::getId, id)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .eq(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM)
                .set(Appointment::getStatus, AppointmentStatusEnum.CANCELLED)
                .set(Appointment::getCancelReason, reason)
                .set(Appointment::getCancelBy, (byte) 0)
                .update();

        if (updated) {
            String timeText = formatAppointmentTimeForDisplay(appointment);
            sendAppointmentMessage(
                    appointment.getUserId(),
                    BIZ_TYPE_APPOINTMENT_AUTO_CANCELLED,
                    "预约已自动取消",
                    String.format("您 %s 的看房预约因超时未确认已自动取消", timeText),
                    appointment.getId()
            );
            sendAppointmentMessage(
                    appointment.getLandlordId(),
                    BIZ_TYPE_APPOINTMENT_AUTO_CANCELLED,
                    "预约已自动取消",
                    String.format("租客 %s 的看房预约因超时未确认已自动取消", appointment.getContactName()),
                    appointment.getId()
            );
        }
        return updated;
    }

    /**
     * 标记爽约（已确认未到场）
     * 幂等操作：仅当状态为已确认时才执行
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markNoShow(Long id, String reason) {
        if (id == null) {
            return false;
        }

        Appointment appointment = this.lambdaQuery()
                .select(Appointment::getId, Appointment::getUserId, Appointment::getLandlordId,
                        Appointment::getContactName, Appointment::getAppointDate,
                        Appointment::getAppointStart, Appointment::getAppointEnd, Appointment::getTimeSlotText)
                .eq(Appointment::getId, id)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .one();
        if (appointment == null) {
            return false;
        }

        boolean updated = this.lambdaUpdate()
                .eq(Appointment::getId, id)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .eq(Appointment::getStatus, AppointmentStatusEnum.CONFIRMED)
                .set(Appointment::getStatus, AppointmentStatusEnum.NO_SHOW)
                .set(Appointment::getCancelReason, reason)
                .update();

        if (updated) {
            String timeText = formatAppointmentTimeForDisplay(appointment);
            sendAppointmentMessage(
                    appointment.getUserId(),
                    BIZ_TYPE_APPOINTMENT_NO_SHOW,
                    "预约已标记爽约",
                    String.format("您 %s 的看房预约已超时未到场，系统已标记为爽约", timeText),
                    appointment.getId()
            );
            sendAppointmentMessage(
                    appointment.getLandlordId(),
                    BIZ_TYPE_APPOINTMENT_NO_SHOW,
                    "租客已爽约",
                    String.format("租客 %s 的看房预约超时未到场，系统已标记为爽约", appointment.getContactName()),
                    appointment.getId()
            );
        }
        return updated;
    }

    /**
     * 批量处理过期预约（XXL-JOB 兜底扫描）
     */
    @Override
    public int markExpiredAppointmentsBatch(int limit) {
        int batchSize = Math.max(1, Math.min(limit, 500));
        int count = 0;

        List<Long> toCancelIds = this.lambdaQuery()
                .select(Appointment::getId)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .eq(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM)
                .isNotNull(Appointment::getAppointStart)
                .lt(Appointment::getAppointStart, LocalDateTime.now())
                .orderByAsc(Appointment::getAppointStart)
                .last("LIMIT " + batchSize)
                .list()
                .stream()
                .map(Appointment::getId)
                .toList();

        for (Long id : toCancelIds) {
            if (autoCancelAppointment(id, "预约超时未确认，系统自动取消(XXL-JOB)")) {
                count++;
            }
        }

        List<Long> toNoShowIds = this.lambdaQuery()
                .select(Appointment::getId)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .eq(Appointment::getStatus, AppointmentStatusEnum.CONFIRMED)
                .isNotNull(Appointment::getAppointEnd)
                .lt(Appointment::getAppointEnd, LocalDateTime.now())
                .orderByAsc(Appointment::getAppointEnd)
                .last("LIMIT " + batchSize)
                .list()
                .stream()
                .map(Appointment::getId)
                .toList();

        for (Long id : toNoShowIds) {
            if (markNoShow(id, "预约超时未到场，系统标记爽约(XXL-JOB)")) {
                count++;
            }
        }

        return count;
    }

    /**
     * 房源出租后批量取消相关预约
     *
     * @param houseId      房源ID
     * @param reason       取消原因
     * @param operatorType 操作人类型：1-租客 2-房东 0-系统自动
     * @return 取消的预约数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelAppointmentsByHouseRented(Long houseId, String reason, byte operatorType) {
        if (houseId == null) {
            return 0;
        }

        // 先查询待取消的预约，获取完整信息用于发送通知
        // 避免查询所有已取消状态的预约，只通知本次被取消的预约
        List<Appointment> appointmentsToCancel = this.lambdaQuery()
                .eq(Appointment::getHouseId, houseId)
                .eq(Appointment::getIsDeleted, (byte) 0)
                .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                .list();

        if (appointmentsToCancel.isEmpty()) {
            return 0;
        }

        // 逐条更新并记录实际取消的预约ID
        // 使用状态约束确保并发安全，避免覆盖其他事务已修改的状态
        List<Long> actuallyCancelledIds = new java.util.ArrayList<>();
        for (Appointment appointment : appointmentsToCancel) {
            boolean success = this.lambdaUpdate()
                    .eq(Appointment::getId, appointment.getId())
                    .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                    .set(Appointment::getStatus, AppointmentStatusEnum.CANCELLED)
                    .set(Appointment::getCancelReason, reason)
                    .set(Appointment::getCancelBy, operatorType)
                    .update();
            if (success) {
                actuallyCancelledIds.add(appointment.getId());
            }
        }

        int updated = actuallyCancelledIds.size();
        if (updated > 0) {
            // 发送通知：仅通知本次实际被取消的预约
            House house = houseService.getById(houseId);
            String houseTitle = house != null ? house.getTitle() : "房源";

            for (Appointment appointment : appointmentsToCancel) {
                if (actuallyCancelledIds.contains(appointment.getId())) {
                    sendAppointmentMessage(
                            appointment.getUserId(),
                            BIZ_TYPE_APPOINTMENT_HOUSE_RENTED,
                            "房源已出租",
                            String.format("很抱歉，您预约的「%s」已出租，预约已取消", houseTitle),
                            appointment.getId()
                    );
                }
            }
        }
        return updated;
    }

    // ==================== 抽取的公共方法 ====================

    /**
     * 发送预约相关消息（包含事务后MQ推送）
     * @param receiverId 接收人ID
     * @param title 消息标题
     * @param content 消息内容
     * @param appointmentId 预约ID
     */
    private void sendAppointmentMessage(Long receiverId, String bizType, String title, String content, Long appointmentId) {
        notificationAppService.sendAppointmentMessage(receiverId, bizType, appointmentId, title, content,
                messageId -> appointmentMessagePublisher.publishCreated(messageId));
    }

    /**
     * 获取预约，不存在则抛异常
     */
    private Appointment getAppointmentOrThrow(Long id) {
        Appointment appointment = this.getById(id);
        if (appointment == null) {
            throw new BusinessException(ResultCode.APPOINTMENT_NOT_FOUND);
        }
        return appointment;
    }

    /**
     * 校验查看权限（租客或房东）
     */
    private void validateViewPermission(Appointment appointment, Long userId) {
        boolean isTenant = userId.equals(appointment.getUserId());
        boolean isLandlord = userId.equals(appointment.getLandlordId());
        if (!isTenant && !isLandlord) {
            throw new BusinessException(ResultCode.APPOINTMENT_NO_PERMISSION);
        }
    }

    /**
     * 校验房东权限
     */
    private void validateLandlordPermission(Appointment appointment, Long userId) {
        if (!userId.equals(appointment.getLandlordId())) {
            throw new BusinessException(ResultCode.APPOINTMENT_NO_PERMISSION);
        }
    }

    /**
     * 校验租客权限
     */
    private void validateTenantPermission(Appointment appointment, Long userId) {
        if (!userId.equals(appointment.getUserId())) {
            throw new BusinessException(ResultCode.APPOINTMENT_NO_PERMISSION);
        }
    }

    /**
     * 校验状态是否允许操作
     */
    private void validateStatusForOperation(AppointmentStatusEnum currentStatus,
                                            AppointmentStatusEnum... allowedStatuses) {
        for (AppointmentStatusEnum allowed : allowedStatuses) {
            if (currentStatus == allowed) {
                return;
            }
        }
        throw new BusinessException(ResultCode.APPOINTMENT_STATUS_NOT_ALLOWED);
    }

    /**
     * 格式化预约时间用于消息展示
     * @return 例如: "2026-01-31 (上午 09:00-12:00)"
     */
    private String formatAppointmentTimeForDisplay(Appointment appointment) {
        if (appointment.getAppointDate() == null) {
            return "";
        }

        String dateStr = appointment.getAppointDate().toString();
        String timeSlot = appointment.getTimeSlotText() != null ? appointment.getTimeSlotText() : "";
        String startTime = appointment.getAppointStart() != null ?
                appointment.getAppointStart().toLocalTime().toString() : "";
        String endTime = appointment.getAppointEnd() != null ?
                appointment.getAppointEnd().toLocalTime().toString() : "";

        if (StringUtils.hasText(timeSlot) && StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            return String.format("%s (%s %s-%s)", dateStr, timeSlot, startTime, endTime);
        } else if (StringUtils.hasText(startTime) && StringUtils.hasText(endTime)) {
            return String.format("%s (%s-%s)", dateStr, startTime, endTime);
        } else {
            return dateStr;
        }
    }

    /**
     * 构建单个预约详情VO
     */
    private AppointmentDetailVO buildDetailVO(Appointment appointment) {
        // 查询房源信息
        House house = houseService.lambdaQuery()
                .select(House::getId, House::getTitle, House::getCoverUrl, House::getRent,
                        House::getProvince, House::getCity, House::getDistrict, House::getAddress)
                .eq(House::getId, appointment.getHouseId())
                .one();

        // 转换VO
        AppointmentDetailVO vo = convertToVO(appointment);
        fillHouseInfo(vo, house);
        return vo;
    }

    /**
     * 实体转VO
     */
    private AppointmentDetailVO convertToVO(Appointment ap) {
        AppointmentDetailVO vo = new AppointmentDetailVO();
        BeanUtil.copyProperties(ap, vo);

        // 特殊字段处理
        if (ap.getStatus() != null) {
            vo.setStatus(ap.getStatus().getCode());
        }
        // 日期时间格式化
        if (ap.getAppointDate() != null) {
            vo.setAppointDate(ap.getAppointDate().toString());
        }
        if (ap.getAppointStart() != null) {
            vo.setAppointStart(ap.getAppointStart().toLocalTime().toString());
        }
        if (ap.getAppointEnd() != null) {
            vo.setAppointEnd(ap.getAppointEnd().toLocalTime().toString());
        }
        return vo;
    }

    /**
     * 构建分页详情VO
     */
    private Page<AppointmentDetailVO> buildDetailPage(Page<Appointment> page) {
        List<Appointment> records = page.getRecords();
        if (records == null || records.isEmpty()) {
            return new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        }

        // 批量查询房源信息
        Set<Long> houseIds = records.stream()
                .map(Appointment::getHouseId)
                .collect(Collectors.toSet());
        Map<Long, House> houseMap = loadHouseMap(houseIds);

        // 转换VO列表
        List<AppointmentDetailVO> voList = records.stream().map(ap -> {
            AppointmentDetailVO vo = convertToVO(ap);
            fillHouseInfo(vo, houseMap.get(ap.getHouseId()));
            return vo;
        }).collect(Collectors.toList());

        Page<AppointmentDetailVO> resultPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        resultPage.setRecords(voList);
        return resultPage;
    }

    /**
     * 批量加载房源信息
     */
    private Map<Long, House> loadHouseMap(Set<Long> houseIds) {
        if (houseIds == null || houseIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<House> houseList = houseService.lambdaQuery()
                .select(House::getId, House::getTitle, House::getCoverUrl, House::getRent,
                        House::getProvince, House::getCity, House::getDistrict, House::getAddress)
                .in(House::getId, houseIds)
                .list();
        return houseList.stream().collect(Collectors.toMap(House::getId, h -> h));
    }

    /**
     * 填充房源信息到VO
     */
    private void fillHouseInfo(AppointmentDetailVO vo, House house) {
        if (house != null) {
            vo.setHouseTitle(house.getTitle());
            vo.setHouseImage(house.getCoverUrl());
            vo.setHousePrice(house.getRent());
            // 拼接地址: 省+市+区+详细地址
            String fullAddress = String.format("%s%s%s%s",
                    house.getProvince(), house.getCity(), house.getDistrict(), house.getAddress());
            vo.setHouseAddress(fullAddress);
        }
    }

    /**
     * 校验时间槽编码
     */
    private void validateTimeSlotCode(String timeSlotCode) {
        if (timeSlotCode == null || timeSlotCode.isBlank()) {
            throw new BusinessException(ResultCode.PARAM_MISSING);
        }
    }

    /**
     * 校验房源状态
     */
    private void validateHouseStatus(HouseStatusEnum houseStatus) {
        if (houseStatus == null) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }

        if (houseStatus != HouseStatusEnum.PUBLISHED) {
            switch (houseStatus) {
                case OFF_SHELF:
                    throw new BusinessException(ResultCode.HOUSE_OFF_SHELF);
                case RENTED:
                    throw new BusinessException(ResultCode.HOUSE_RENTED);
                case AUDITING:
                    throw new BusinessException(ResultCode.HOUSE_AUDITING);
                default:
                    throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
            }
        }
    }

    /**
     * 校验并解析时间
     */
    private TimeRange validateAndParseTime(AppointmentCreateDTO appointmentCreateDTO) {
        LocalDate date;
        LocalTime start, end;

        try {
            date = LocalDate.parse(appointmentCreateDTO.getAppointDate());
            start = LocalTime.parse(appointmentCreateDTO.getAppointStart());
            end = LocalTime.parse(appointmentCreateDTO.getAppointEnd());
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_FORMAT_ERROR);
        }

        LocalDateTime startDt = LocalDateTime.of(date, start);
        LocalDateTime endDt = LocalDateTime.of(date, end);

        // end 必须大于 start
        if (!endDt.isAfter(startDt)) {
            throw new BusinessException(ResultCode.PARAM_RANGE_ERROR);
        }

        // 至少提前24h预约
        if (startDt.isBefore(LocalDateTime.now().plusHours(24))) {
            throw new BusinessException(ResultCode.APPOINTMENT_TIME_TOO_EARLY);
        }

        return new TimeRange(date, startDt, endDt);
    }

    /**
     * 预约编号格式: APT20260131-483920
     * @return 格式化预约编号
     */
    private String generateAppointmentNo() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        long snowflake = IdUtil.getSnowflakeNextId();
        // 取后10位数字作为后缀
        String suffix = String.format("%010d", snowflake % 10000000000L);
        return "APT" + date + "-" + suffix;
    }

    /**
     * 时间范围内部类
     */
    private static class TimeRange {
        private final LocalDate date;
        private final LocalDateTime startDateTime;
        private final LocalDateTime endDateTime;

        public TimeRange(LocalDate date, LocalDateTime startDateTime, LocalDateTime endDateTime) {
            this.date = date;
            this.startDateTime = startDateTime;
            this.endDateTime = endDateTime;
        }

        public LocalDate getDate() {
            return date;
        }

        public LocalDateTime getStartDateTime() {
            return startDateTime;
        }

        public LocalDateTime getEndDateTime() {
            return endDateTime;
        }
    }
}
