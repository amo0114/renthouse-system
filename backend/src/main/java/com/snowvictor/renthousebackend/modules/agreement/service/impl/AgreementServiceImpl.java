package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.common.notification.NotificationRequest;
import com.snowvictor.renthousebackend.modules.agreement.publisher.AgreementMessagePublisher;
import com.snowvictor.renthousebackend.modules.agreement.publisher.AgreementTimeoutProducer;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementApplyDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.TerminateDTO;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;
import com.snowvictor.renthousebackend.modules.appointment.mapper.AppointmentMapper;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同命令服务实现类
 * 职责：所有合同相关的写操作（创建、更新、删除）
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgreementServiceImpl extends ServiceImpl<AgreementMapper, Agreement> implements AgreementService {

    private final HouseService houseService;
    private final RedissonClient redissonClient;
    private final SysUserService sysUserService;
    private final AppointmentMapper appointmentMapper;
    private final AgreementTimeoutProducer agreementTimeoutProducer;
    private final AgreementMessagePublisher agreementMessagePublisher;
    private final NotificationAppService notificationAppService;
    private final PlatformTransactionManager transactionManager;

    private RentBillService rentBillService;

    @org.springframework.beans.factory.annotation.Autowired
    public void setRentBillService(@org.springframework.context.annotation.Lazy RentBillService rentBillService) {
        this.rentBillService = rentBillService;
    }

    /** 超时策略：24h / 2h / 24h */
    private static final long WAIT_SIGN_HOURS = 24;
    private static final long WAIT_TENANT_SIGN_HOURS = 2;
    private static final long WAIT_LANDLORD_SIGN_HOURS = 24;

    private static final String BIZ_TYPE_AGREEMENT_APPLY = "AGREEMENT_APPLY";
    private static final String BIZ_TYPE_AGREEMENT_APPROVED = "AGREEMENT_APPROVED";
    private static final String BIZ_TYPE_AGREEMENT_REJECTED = "AGREEMENT_REJECTED";
    private static final String BIZ_TYPE_AGREEMENT_TENANT_SIGNED = "AGREEMENT_TENANT_SIGNED";
    private static final String BIZ_TYPE_AGREEMENT_LANDLORD_SIGNED = "AGREEMENT_LANDLORD_SIGNED";
    private static final String BIZ_TYPE_AGREEMENT_TIMEOUT = "AGREEMENT_TIMEOUT";
    private static final String BIZ_TYPE_AGREEMENT_CANCELLED = "AGREEMENT_CANCELLED";

    @Override
    public void createAgreement(AgreementApplyDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        Long houseId = dto.getHouseId();

        RLock lock = redissonClient.getLock("lock:agreement:house:" + houseId);
        try {
            if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                executeInTransaction(() -> createAgreementInTransaction(userId, dto));
            } else {
                throw new BusinessException(ResultCode.SYSTEM_BUSY);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void createAgreementInTransaction(Long userId, AgreementApplyDTO dto) {
        Long houseId = dto.getHouseId();
        House house = houseService.getById(houseId);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }
        if (house.getStatus() != HouseStatusEnum.PUBLISHED) {
            throw new BusinessException(ResultCode.HOUSE_STATUS_ERROR, "房源非发布状态，不可申请");
        }
        if (userId.equals(house.getLandlordId())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "房东不能申请自己的房源");
        }

        LocalDate startDate = dto.getStartDate();
        LocalDate endDate = dto.getEndDate();
        if (startDate.isAfter(endDate)) {
            throw new BusinessException(ResultCode.AGREEMENT_DATE_INVALID, "起租日期不能晚于结束日期");
        }
        if (startDate.isBefore(LocalDate.now())) {
            throw new BusinessException(ResultCode.AGREEMENT_DATE_INVALID, "起租日期不能早于今天");
        }

        String checkInTime = house.getCheckInTime();
        if (StrUtil.isNotBlank(checkInTime)) {
            try {
                LocalDate checkInDate = LocalDate.parse(checkInTime, DateTimeFormatter.ISO_LOCAL_DATE);
                if (startDate.isBefore(checkInDate)) {
                    throw new BusinessException(ResultCode.AGREEMENT_DATE_INVALID, "起租日期不能早于可入住日期");
                }
            } catch (Exception ex) {
                log.warn("解析可入住日期失败: houseId={}, checkInTime={}", houseId, checkInTime);
            }
        }

        Integer minLease = house.getMinLease();
        if (minLease != null) {
            LocalDate minEndDate = startDate.plusMonths(minLease).minusDays(1);
            if (endDate.isBefore(minEndDate)) {
                throw new BusinessException(ResultCode.AGREEMENT_LEASE_TOO_SHORT);
            }
        }

        if (dto.getRentMoney() == null || house.getRent() == null
                || dto.getRentMoney().compareTo(house.getRent()) != 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "租金信息不一致，请刷新房源信息");
        }

        String payMethod = house.getPayMethod();
        if (StrUtil.isBlank(payMethod) || (StrUtil.isNotBlank(dto.getPayMethod())
                && !StrUtil.equals(dto.getPayMethod(), payMethod))) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不一致，请刷新房源信息");
        }

        if (dto.getPayDay() != null) {
            List<Integer> allowedPayDays = List.of(5, 10, 15, 20, 25);
            if (!allowedPayDays.contains(dto.getPayDay())) {
                throw new BusinessException(ResultCode.PARAM_RANGE_ERROR, "付款日仅支持 5/10/15/20/25 号");
            }
        }

        if (dto.getRentMoney().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.PARAM_RANGE_ERROR, "租金金额必须大于 0");
        }

        PayMethodRule payMethodRule = parsePayMethodRule(payMethod);
        BigDecimal depositMoney = dto.getRentMoney().multiply(BigDecimal.valueOf(payMethodRule.depositMonths));

        if (dto.getPayDay() == null) {
            dto.setPayDay(5);
        }

        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<Agreement> checkWrapper = new LambdaQueryWrapper<>();
        checkWrapper.eq(Agreement::getHouseId, houseId)
                .and(w -> w
                        .eq(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE)
                        .or(w2 -> w2
                                .in(Agreement::getStatus, AgreementStatusEnum.WAIT_SIGN,
                                        AgreementStatusEnum.WAIT_TENANT_SIGN,
                                        AgreementStatusEnum.WAIT_LANDLORD_SIGN)
                                .gt(Agreement::getSignDeadline, now))
                )
                .le(Agreement::getStartDate, dto.getEndDate())
                .ge(Agreement::getEndDate, dto.getStartDate());

        if (this.count(checkWrapper) > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该房源在指定日期内已被预订或租出");
        }

        Agreement agreement = BeanUtil.copyProperties(dto, Agreement.class);
        agreement.setId(IdUtil.getSnowflakeNextId());
        agreement.setContractNo("CN" + IdUtil.getSnowflakeNextIdStr());
        agreement.setTenantId(userId);
        agreement.setLandlordId(house.getLandlordId());
        agreement.setPayMethod(payMethod);
        agreement.setDepositMoney(depositMoney);
        agreement.setStatus(AgreementStatusEnum.WAIT_SIGN);

        LocalDateTime deadline = LocalDateTime.now().plusHours(WAIT_SIGN_HOURS);
        agreement.setSignDeadline(deadline);
        this.save(agreement);
        agreementTimeoutProducer.sendTimeoutCheckAfterCommit(agreement.getId(), deadline);

        sendAgreementMessage(
                house.getLandlordId(),
                BIZ_TYPE_AGREEMENT_APPLY,
                agreement.getId(),
                "新的租约申请",
                "租客已提交签约申请，合同编号 " + agreement.getContractNo() + "，请尽快审批。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void tenantSign(Long id, String signUrl) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (!agreement.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        if (agreement.getStatus() != AgreementStatusEnum.WAIT_TENANT_SIGN) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可租客签署");
        }

        if (agreement.getSignDeadline() != null && LocalDateTime.now().isAfter(agreement.getSignDeadline())) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "签署已超时，合同已失效");
        }

        agreement.setTenantSign(signUrl);
        agreement.setTenantSignTime(LocalDateTime.now());
        agreement.setStatus(AgreementStatusEnum.WAIT_LANDLORD_SIGN);

        LocalDateTime deadline = LocalDateTime.now().plusHours(WAIT_LANDLORD_SIGN_HOURS);
        agreement.setSignDeadline(deadline);
        this.updateById(agreement);
        agreementTimeoutProducer.sendTimeoutCheckAfterCommit(agreement.getId(), deadline);

        sendAgreementMessage(
                agreement.getLandlordId(),
                BIZ_TYPE_AGREEMENT_TENANT_SIGNED,
                agreement.getId(),
                "租客已签署合同",
                "租客已完成签署，合同编号 " + agreement.getContractNo() + "，请尽快签署。"
        );
    }

    @Override
    public void landlordSign(Long id, String signUrl) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (!agreement.getLandlordId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        if (agreement.getStatus() != AgreementStatusEnum.WAIT_LANDLORD_SIGN) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可房东签署");
        }

        if (agreement.getSignDeadline() != null && LocalDateTime.now().isAfter(agreement.getSignDeadline())) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "签署已超时，合同已失效");
        }

        // 分布式锁在事务外获取，避免锁释放后事务未提交导致的幻读问题
        RLock lock = redissonClient.getLock("lock:agreement:house:" + agreement.getHouseId());
        try {
            // 锁持有时间增加到30秒，覆盖完整事务周期
            if (lock.tryLock(5, 30, TimeUnit.SECONDS)) {
                executeInTransaction(() -> {
                    doLandlordSignInTransaction(signUrl, agreement);
                    sendAgreementMessage(
                            agreement.getTenantId(),
                            BIZ_TYPE_AGREEMENT_LANDLORD_SIGNED,
                            agreement.getId(),
                            "合同已生效",
                            "房东已完成签署，合同编号 " + agreement.getContractNo() + "，合同已生效。"
                    );
                });
            } else {
                throw new BusinessException(ResultCode.SYSTEM_BUSY);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            if (lock.isHeldByCurrentThread()) lock.unlock();
        }
    }

    /**
     * 房东签署合同的内部事务方法
     *
     * <p>重构说明：
     * <ul>
     *   <li>将事务逻辑从 landlordSign 提取到独立方法</li>
     *   <li>确保锁在事务外获取，事务在锁内执行</li>
     *   <li>避免锁释放后事务未提交导致的并发问题</li>
     * </ul>
     *
     * @param signUrl 签名图片URL
     * @param agreement 合同实体（已加载）
     */
    private void doLandlordSignInTransaction(String signUrl, Agreement agreement) {
        House house = houseService.getById(agreement.getHouseId());
        if (house.getStatus() == HouseStatusEnum.RENTED) {
            throw new BusinessException(ResultCode.HOUSE_STATUS_ERROR, "房源已租出，签署失败");
        }

        agreement.setLandlordSign(signUrl);
        agreement.setLandlordSignTime(LocalDateTime.now());
        agreement.setEffectiveTime(LocalDateTime.now());
        agreement.setStatus(AgreementStatusEnum.EFFECTIVE);
        agreement.setSignDeadline(null);
        this.updateById(agreement);

        house.setStatus(HouseStatusEnum.RENTED);
        houseService.updateById(house);

        PayMethodRule payRule = parsePayMethodRule(agreement.getPayMethod());
        rentBillService.createDepositBill(agreement);
        String billMonth = agreement.getStartDate().format(DatePattern.NORM_MONTH_FORMATTER);
        rentBillService.createRentBill(agreement, agreement.getStartDate(), billMonth, payRule.payMonths);

        cancelFutureAppointments(house.getId(), agreement.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (!agreement.getLandlordId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        if (agreement.getStatus() != AgreementStatusEnum.WAIT_SIGN) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可审批");
        }

        if (agreement.getSignDeadline() != null && LocalDateTime.now().isAfter(agreement.getSignDeadline())) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "签署已超时，合同已失效");
        }

        LocalDateTime deadline = LocalDateTime.now().plusHours(WAIT_TENANT_SIGN_HOURS);
        agreement.setStatus(AgreementStatusEnum.WAIT_TENANT_SIGN);
        agreement.setSignDeadline(deadline);
        this.updateById(agreement);
        agreementTimeoutProducer.sendTimeoutCheckAfterCommit(agreement.getId(), deadline);

        sendAgreementMessage(
                agreement.getTenantId(),
                BIZ_TYPE_AGREEMENT_APPROVED,
                agreement.getId(),
                "合同已通过审批",
                "房东已同意签约，合同编号 " + agreement.getContractNo() + "，请尽快签署。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (!agreement.getLandlordId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        if (agreement.getStatus().getCode() >= AgreementStatusEnum.EFFECTIVE.getCode()) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "已生效/结束合同不可拒绝");
        }

        agreement.setStatus(AgreementStatusEnum.INVALID);
        this.updateById(agreement);

        sendAgreementMessage(
                agreement.getTenantId(),
                BIZ_TYPE_AGREEMENT_REJECTED,
                agreement.getId(),
                "合同被拒绝",
                "房东已拒绝签约申请，合同编号 " + agreement.getContractNo() + "。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (!agreement.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        if (agreement.getStatus() != AgreementStatusEnum.WAIT_SIGN && agreement.getStatus() != AgreementStatusEnum.WAIT_TENANT_SIGN) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可取消");
        }

        agreement.setStatus(AgreementStatusEnum.INVALID);
        this.updateById(agreement);

        sendAgreementMessage(
                agreement.getLandlordId(),
                BIZ_TYPE_AGREEMENT_CANCELLED,
                agreement.getId(),
                "合同申请已取消",
                "租客已取消签约申请，合同编号 " + agreement.getContractNo() + "。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminateAgreement(Long id, TerminateDTO dto) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (agreement.getStatus() != AgreementStatusEnum.EFFECTIVE) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "仅生效中合同可解约");
        }

        agreement.setStatus(AgreementStatusEnum.TERMINATED);
        agreement.setTerminateReason(dto.getTerminateReason());
        agreement.setTerminateTime(LocalDateTime.now());
        this.updateById(agreement);

        House house = houseService.getById(agreement.getHouseId());
        if (house != null && house.getStatus() == HouseStatusEnum.RENTED) {
            house.setStatus(HouseStatusEnum.PUBLISHED);
            houseService.updateById(house);
        }

        voidUnpaidBills(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean voidExpiredAgreement(Long agreementId, String reason) {
        if (agreementId == null) {
            return false;
        }
        Agreement agreement = this.getById(agreementId);
        if (agreement == null) {
            return false;
        }

        boolean updated = this.lambdaUpdate()
                .eq(Agreement::getId, agreementId)
                .eq(Agreement::getIsDeleted, (byte) 0)
                .in(Agreement::getStatus,
                        AgreementStatusEnum.WAIT_SIGN,
                        AgreementStatusEnum.WAIT_TENANT_SIGN,
                        AgreementStatusEnum.WAIT_LANDLORD_SIGN)
                .isNotNull(Agreement::getSignDeadline)
                .le(Agreement::getSignDeadline, LocalDateTime.now())
                .set(Agreement::getStatus, AgreementStatusEnum.INVALID)
                .update();

        if (updated) {
            log.info("[AGREEMENT-VOID] agreementId={}, reason={}", agreementId, reason);
            String content = "合同编号 " + agreement.getContractNo() + " 超时未完成签署，系统已自动作废。";
            sendAgreementMessage(
                    agreement.getTenantId(),
                    BIZ_TYPE_AGREEMENT_TIMEOUT,
                    agreementId,
                    "合同已超时作废",
                    content
            );
            sendAgreementMessage(
                    agreement.getLandlordId(),
                    BIZ_TYPE_AGREEMENT_TIMEOUT,
                    agreementId,
                    "合同已超时作废",
                    content
            );
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int voidExpiredAgreementsBatch(int limit, String reason) {
        int batchSize = Math.max(1, Math.min(limit, 500));

        List<Long> ids = this.lambdaQuery()
                .select(Agreement::getId)
                .eq(Agreement::getIsDeleted, (byte) 0)
                .in(Agreement::getStatus,
                        AgreementStatusEnum.WAIT_SIGN,
                        AgreementStatusEnum.WAIT_TENANT_SIGN,
                        AgreementStatusEnum.WAIT_LANDLORD_SIGN)
                .isNotNull(Agreement::getSignDeadline)
                .le(Agreement::getSignDeadline, LocalDateTime.now())
                .orderByAsc(Agreement::getSignDeadline)
                .last("LIMIT " + batchSize)
                .list()
                .stream()
                .map(Agreement::getId)
                .toList();

        if (ids.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (Long id : ids) {
            if (voidExpiredAgreement(id, reason)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void voidUnpaidBills(Long agreementId) {
        if (agreementId == null) {
            return;
        }
        boolean updated = rentBillService.lambdaUpdate()
                .eq(RentBill::getAgreementId, agreementId)
                .in(RentBill::getStatus, BillStatusEnum.WAIT_PAY, BillStatusEnum.OVERDUE)
                .ne(RentBill::getBillType, (byte) 2)
                .set(RentBill::getStatus, BillStatusEnum.INVALID)
                .update();
        if (updated) {
            log.info("[AGREEMENT-BILL-VOID] 作废未支付账单: agreementId={}", agreementId);
        }
    }

    // ==================== 私有辅助方法 ====================

    private void sendAgreementMessage(Long receiverId, String bizType, Long agreementId, String title, String content) {
        Agreement agreement = this.getById(agreementId);
        String detail = buildAgreementNotifyDetail(agreement);
        String fullContent = content + (detail.isEmpty() ? "" : " " + detail);

        notificationAppService.sendAgreementMessage(receiverId, bizType, agreementId, title, fullContent,
                messageId -> agreementMessagePublisher.publish(messageId));
    }

    private String buildAgreementNotifyDetail(Agreement agreement) {
        StringBuilder sb = new StringBuilder();
        House house = houseService.getById(agreement.getHouseId());
        if (house != null && StrUtil.isNotBlank(house.getTitle())) {
            sb.append("房源：").append(house.getTitle()).append("，");
        }
        if (agreement.getStartDate() != null && agreement.getEndDate() != null) {
            sb.append("租期：").append(agreement.getStartDate()).append(" ~ ").append(agreement.getEndDate()).append("，");
        }
        if (agreement.getRentMoney() != null) {
            sb.append("租金：").append(agreement.getRentMoney().toPlainString()).append("，");
        }
        if (StrUtil.isNotBlank(agreement.getPayMethod())) {
            sb.append("付款方式：").append(formatPayMethod(agreement.getPayMethod())).append("，");
        }
        if (sb.length() == 0) {
            return "";
        }
        sb.setLength(sb.length() - 1);
        return sb.toString();
    }

    private PayMethodRule parsePayMethodRule(String payMethod) {
        if (StrUtil.isBlank(payMethod)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        Pattern pattern = Pattern.compile("^y(\\d+)f(\\d+)$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(payMethod.trim());
        if (!matcher.matches()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        int depositMonths = Integer.parseInt(matcher.group(1));
        int payMonths = Integer.parseInt(matcher.group(2));
        if (depositMonths < 1 || payMonths < 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        return new PayMethodRule(depositMonths, payMonths);
    }

    private String formatPayMethod(String payMethod) {
        if (StrUtil.isBlank(payMethod)) {
            return "";
        }
        Matcher matcher = Pattern.compile("^y(\\d+)f(\\d+)$", Pattern.CASE_INSENSITIVE).matcher(payMethod.trim());
        if (!matcher.matches()) {
            return payMethod;
        }
        return "押" + matcher.group(1) + "付" + matcher.group(2);
    }

    private static class PayMethodRule {
        private final int depositMonths;
        private final int payMonths;

        private PayMethodRule(int depositMonths, int payMonths) {
            this.depositMonths = depositMonths;
            this.payMonths = payMonths;
        }
    }

    private void cancelFutureAppointments(Long houseId, Long agreementId) {
        if (houseId == null) {
            return;
        }

        List<Appointment> pendingAppointments = appointmentMapper.selectList(
                new LambdaQueryWrapper<Appointment>()
                        .eq(Appointment::getHouseId, houseId)
                        .eq(Appointment::getIsDeleted, (byte) 0)
                        .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
        );

        if (pendingAppointments.isEmpty()) {
            return;
        }

        int cancelledCount = 0;
        for (Appointment appointment : pendingAppointments) {
            int updated = appointmentMapper.update(
                    null,
                    new LambdaUpdateWrapper<Appointment>()
                            .eq(Appointment::getId, appointment.getId())
                            .in(Appointment::getStatus, AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                            .set(Appointment::getStatus, AppointmentStatusEnum.CANCELLED)
                            .set(Appointment::getCancelReason, "房源已租出，预约自动取消")
                            .set(Appointment::getCancelBy, (byte) 0)
            );
            if (updated > 0) {
                cancelledCount++;
                sendAppointmentCancelMessage(appointment, houseId, agreementId);
            }
        }

        log.info("[AGREEMENT-CANCEL-APPOINTMENTS] 合同生效，取消预约: agreementId={}, houseId={}, cancelledCount={}",
                agreementId, houseId, cancelledCount);
    }

    private void sendAppointmentCancelMessage(Appointment appointment, Long houseId, Long agreementId) {
        House house = houseService.getById(houseId);
        String houseTitle = house != null ? house.getTitle() : "房源";
        String content = String.format("您预约的房源【%s】已被租出，您的看房预约已自动取消。", houseTitle);

        NotificationRequest request = NotificationRequest.builder()
                .receiverId(appointment.getUserId())
                .title("预约已取消")
                .content(content)
                .type(MessageTypeEnum.APPOINTMENT.name())
                .bizType("APPOINTMENT_AUTO_CANCEL")
                .bizId(appointment.getId())
                .build();
        notificationAppService.sendNotification(request);
    }

    private void executeInTransaction(Runnable action) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> action.run());
    }
}
