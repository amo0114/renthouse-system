package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.lock.DistributedLockTemplate;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementApplyDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.TerminateDTO;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementSignedEvent;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementTerminatedEvent;
import com.snowvictor.renthousebackend.modules.agreement.helper.AgreementNotificationHelper;
import com.snowvictor.renthousebackend.modules.agreement.helper.PayMethodHelper;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.agreement.publisher.AgreementMessagePublisher;
import com.snowvictor.renthousebackend.modules.agreement.publisher.AgreementTimeoutProducer;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.house.event.HouseRentedEvent;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 合同命令服务实现类
 * 职责：所有合同相关的写操作（创建、更新、删除）
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgreementServiceImpl extends ServiceImpl<AgreementMapper, Agreement> implements AgreementService {

    private final HouseService houseService;
    private final DistributedLockTemplate lockTemplate;
    private final AgreementTimeoutProducer agreementTimeoutProducer;
    private final AgreementMessagePublisher agreementMessagePublisher;
    private final PlatformTransactionManager transactionManager;
    private final ApplicationEventPublisher eventPublisher;
    private final AgreementNotificationHelper notificationHelper;
    private final PayMethodHelper payMethodHelper;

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

        String lockKey = "lock:agreement:house:" + houseId;
        lockTemplate.executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(30),
                () -> executeInTransaction(() -> createAgreementInTransaction(userId, dto)));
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

        PayMethodHelper.PayMethodRule payMethodRule = payMethodHelper.parsePayMethodRule(payMethod);
        BigDecimal depositMoney = dto.getRentMoney().multiply(BigDecimal.valueOf(payMethodRule.getDepositMonths()));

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

        notificationHelper.sendAgreementMessage(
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

        notificationHelper.sendAgreementMessage(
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
        String lockKey = "lock:agreement:house:" + agreement.getHouseId();
        lockTemplate.executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(30), () -> {
            executeInTransaction(() -> {
                doLandlordSignInTransaction(signUrl, agreement);
                notificationHelper.sendAgreementMessage(
                        agreement.getTenantId(),
                        BIZ_TYPE_AGREEMENT_LANDLORD_SIGNED,
                        agreement.getId(),
                        "合同已生效",
                        "房东已完成签署，合同编号 " + agreement.getContractNo() + "，合同已生效。"
                );
            });
        });
    }

    /**
     * 房东签署合同的内部事务方法
     *
     * <p>重构说明：
     * <ul>
     *   <li>将事务逻辑从 landlordSign 提取到独立方法</li>
     *   <li>确保锁在事务外获取，事务在锁内执行</li>
     *   <li>避免锁释放后事务未提交导致的并发问题</li>
     *   <li>使用事件驱动解耦账单创建，避免循环依赖</li>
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

        // 发布合同签署完成事件，由事件监听器处理账单创建
        // 解耦 AgreementService 与 RentBillService 的循环依赖
        eventPublisher.publishEvent(new AgreementSignedEvent(
                this,
                agreement.getId(),
                agreement.getHouseId(),
                agreement.getTenantId(),
                agreement.getLandlordId(),
                agreement.getStartDate(),
                agreement.getPayMethod(),
                agreement.getDepositMoney(),
                agreement.getRentMoney()
        ));

        // 发布房源租出事件，由事件监听器处理预约取消
        // 解耦 AgreementService 与 AppointmentService 的直接依赖
        eventPublisher.publishEvent(new HouseRentedEvent(
                this,
                house.getId(),
                agreement.getId(),
                agreement.getTenantId(),
                agreement.getLandlordId(),
                agreement.getStartDate()
        ));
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

        notificationHelper.sendAgreementMessage(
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

        notificationHelper.sendAgreementMessage(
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

        notificationHelper.sendAgreementMessage(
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

        // 发布合同终止事件，由事件监听器处理账单作废，解耦 AgreementService 与 RentBillService
        eventPublisher.publishEvent(new AgreementTerminatedEvent(
                this,
                agreement.getId(),
                agreement.getHouseId(),
                agreement.getTenantId(),
                agreement.getLandlordId(),
                agreement.getEndDate(),
                dto.getTerminateReason()
        ));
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
            notificationHelper.sendAgreementMessage(
                    agreement.getTenantId(),
                    BIZ_TYPE_AGREEMENT_TIMEOUT,
                    agreementId,
                    "合同已超时作废",
                    content
            );
            notificationHelper.sendAgreementMessage(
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

    // ==================== 私有辅助方法 ====================

    private void executeInTransaction(Runnable action) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> action.run());
    }
}
