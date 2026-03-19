package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.publisher.AgreementMessagePublisher;
import com.snowvictor.renthousebackend.common.publisher.AgreementTimeoutProducer;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementApplyDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.TerminateDTO;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;

/**
 * <p>
 * 租赁合同表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgreementServiceImpl extends ServiceImpl<AgreementMapper, Agreement> implements AgreementService {

    private final HouseService houseService;
    private final RedissonClient redissonClient;
    private final SysUserService sysUserService;
    private final AppointmentService appointmentService;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static volatile String agreementTemplate;

    private RentBillService rentBillService;

    @org.springframework.beans.factory.annotation.Autowired
    public void setRentBillService(@org.springframework.context.annotation.Lazy RentBillService rentBillService) {
        this.rentBillService = rentBillService;
    }
    private final AgreementTimeoutProducer agreementTimeoutProducer;
    private final SysMessageService sysMessageService;
    private final AgreementMessagePublisher agreementMessagePublisher;

    /** 超时策略：24h / 2h / 24h */
    private static final long WAIT_SIGN_HOURS = 24;          // WAIT_SIGN 等房东审批
    private static final long WAIT_TENANT_SIGN_HOURS = 2;    // WAIT_TENANT_SIGN 等租客签
    private static final long WAIT_LANDLORD_SIGN_HOURS = 24; // WAIT_LANDLORD_SIGN 等房东签

    private static final String BIZ_TYPE_AGREEMENT_APPLY = "AGREEMENT_APPLY";
    private static final String BIZ_TYPE_AGREEMENT_APPROVED = "AGREEMENT_APPROVED";
    private static final String BIZ_TYPE_AGREEMENT_REJECTED = "AGREEMENT_REJECTED";
    private static final String BIZ_TYPE_AGREEMENT_TENANT_SIGNED = "AGREEMENT_TENANT_SIGNED";
    private static final String BIZ_TYPE_AGREEMENT_LANDLORD_SIGNED = "AGREEMENT_LANDLORD_SIGNED";
    private static final String BIZ_TYPE_AGREEMENT_TIMEOUT = "AGREEMENT_TIMEOUT";
    private static final String BIZ_TYPE_AGREEMENT_CANCELLED = "AGREEMENT_CANCELLED";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createAgreement(AgreementApplyDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        Long houseId = dto.getHouseId();

        // 1. 获取分布式锁 (防止同一房源并发申请/签约)
        RLock lock = redissonClient.getLock("lock:agreement:house:" + houseId);
        try {
            if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                // 2. 校验房源状态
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

                // 3. 校验租期重叠 (防止存在生效中或流程中的合同与新申请时间冲突)
                // 冲突条件：存在 (status IN (0,1,2,3)) AND (start <= newEnd AND end >= newStart)
                /*LambdaQueryWrapper<Agreement> checkWrapper = new LambdaQueryWrapper<>();
                checkWrapper.eq(Agreement::getHouseId, houseId)
                        .in(Agreement::getStatus,
                                AgreementStatusEnum.WAIT_SIGN,
                                AgreementStatusEnum.WAIT_TENANT_SIGN,
                                AgreementStatusEnum.WAIT_LANDLORD_SIGN,
                                AgreementStatusEnum.EFFECTIVE)
                        .le(Agreement::getStartDate, dto.getEndDate())
                        .ge(Agreement::getEndDate, dto.getStartDate());*/
                // 冲突条件：
                // - 已生效(EFFECTIVE) 永远冲突
                // - 流程中(0/1/2) 仅未过期(sign_deadline > now) 才冲突
                LocalDateTime now = LocalDateTime.now();
                LambdaQueryWrapper<Agreement> checkWrapper = new LambdaQueryWrapper<>();
                checkWrapper.eq(Agreement::getHouseId,houseId)
                        .and(w -> w
                                .eq(Agreement::getStatus,AgreementStatusEnum.EFFECTIVE)
                                .or(w2 -> w2
                                        .in(Agreement::getStatus,AgreementStatusEnum.WAIT_SIGN,
                                                AgreementStatusEnum.WAIT_TENANT_SIGN,
                                                AgreementStatusEnum.WAIT_LANDLORD_SIGN)
                                        .gt(Agreement::getSignDeadline,now))
                        )
                        .le(Agreement::getStartDate, dto.getEndDate())
                        .ge(Agreement::getEndDate, dto.getStartDate());

                if (this.count(checkWrapper) > 0) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "该房源在指定日期内已被预订或租出");
                }

                // 4. 创建合同
                Agreement agreement = BeanUtil.copyProperties(dto, Agreement.class);
                agreement.setId(IdUtil.getSnowflakeNextId());
                agreement.setContractNo("CN" + IdUtil.getSnowflakeNextIdStr());
                agreement.setTenantId(userId);
                agreement.setLandlordId(house.getLandlordId());
                agreement.setPayMethod(payMethod);
                agreement.setDepositMoney(depositMoney);
                // 待签署(0)
                agreement.setStatus(AgreementStatusEnum.WAIT_SIGN);
                // 暂时不设置 content, template 可在详情查询时动态生成
                LocalDateTime deadline = LocalDateTime.now().plusHours(WAIT_SIGN_HOURS);
                agreement.setSignDeadline(deadline);
                this.save(agreement);
                agreementTimeoutProducer.sendTimeoutCheckAfterCommit(agreement.getId(),deadline);
                sendAgreementMessage(
                        house.getLandlordId(),
                        BIZ_TYPE_AGREEMENT_APPLY,
                        agreement.getId(),
                        "新的租约申请",
                        "租客已提交签约申请，合同编号 " + agreement.getContractNo() + "，请尽快审批。"
                );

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

    @Override
    public IPage<AgreementPageVO> getTenantAgreementPage(AgreementPageQueryDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        Page<Agreement> page = new Page<>(dto.getPageNo(), dto.getPageSize());

        LambdaQueryWrapper<Agreement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Agreement::getTenantId, userId);
        if (dto.getStatusList() != null && !dto.getStatusList().isEmpty()) {
            wrapper.in(Agreement::getStatus, dto.getStatusList());
        } else if (dto.getStatus() != null) {
            wrapper.eq(Agreement::getStatus, dto.getStatus());
        }
        wrapper.orderByDesc(Agreement::getCreateTime);

        Page<Agreement> result = this.page(page, wrapper);
        return convertToVOPage(result);
    }

    @Override
    public IPage<AgreementPageVO> getLandlordAgreementPage(AgreementPageQueryDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        Page<Agreement> page = new Page<>(dto.getPageNo(), dto.getPageSize());

        LambdaQueryWrapper<Agreement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Agreement::getLandlordId, userId);
        if (dto.getStatusList() != null && !dto.getStatusList().isEmpty()) {
            wrapper.in(Agreement::getStatus, dto.getStatusList());
        } else if (dto.getStatus() != null) {
            wrapper.eq(Agreement::getStatus, dto.getStatus());
        }
        wrapper.orderByDesc(Agreement::getCreateTime);

        Page<Agreement> result = this.page(page, wrapper);
        return convertToVOPage(result);
    }

    @Override
    public IPage<AgreementPageVO> getAdminAgreementPage(AgreementPageQueryDTO dto) {
        Page<Agreement> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        LambdaQueryWrapper<Agreement> wrapper = new LambdaQueryWrapper<>();
        if (dto.getStatusList() != null && !dto.getStatusList().isEmpty()) {
            wrapper.in(Agreement::getStatus, dto.getStatusList());
        } else if (dto.getStatus() != null) {
            wrapper.eq(Agreement::getStatus, dto.getStatus());
        }
        wrapper.orderByDesc(Agreement::getCreateTime);
        Page<Agreement> result = this.page(page, wrapper);
        return convertToVOPage(result);
    }

    private IPage<AgreementPageVO> convertToVOPage(Page<Agreement> page) {
        if (page.getRecords().isEmpty()) {
            return new Page<>(); // empty
        }

        // 批量查询房源标题和用户名称
        List<Long> houseIds = page.getRecords().stream().map(Agreement::getHouseId).distinct().toList();
        List<Long> userIds = page.getRecords().stream().map(Agreement::getTenantId).collect(Collectors.toList());
        userIds.addAll(page.getRecords().stream().map(Agreement::getLandlordId).toList());
        List<Long> distinctUserIds = userIds.stream().distinct().toList();

        Map<Long, House> houseMap = houseService.listByIds(houseIds).stream()
                .collect(Collectors.toMap(House::getId, h -> h));
        Map<Long, String> userMap = sysUserService.listByIds(distinctUserIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> StrUtil.isNotBlank(u.getRealName()) ? u.getRealName() : u.getNickname()));

        return page.convert(a -> {
            AgreementPageVO vo = BeanUtil.copyProperties(a, AgreementPageVO.class);
            House house = houseMap.get(a.getHouseId());
            if (house != null) {
                vo.setHouseTitle(house.getTitle());
                vo.setHouseCover(house.getCoverUrl());
                vo.setHouseAddress(house.getAddress());
            } else {
                vo.setHouseTitle("未知房源");
            }
            vo.setTenantName(userMap.getOrDefault(a.getTenantId(), "未知用户"));
            vo.setLandlordName(userMap.getOrDefault(a.getLandlordId(), "未知用户"));
            return vo;
        });
    }

    @Override
    public AgreementDetailVO getAgreementDetail(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        Long userId = UserContext.getRequiredUserId();
        // 权限校验：租客、房东、管理员
        if (!UserContext.isAdmin()
                && !userId.equals(agreement.getTenantId())
                && !userId.equals(agreement.getLandlordId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        AgreementDetailVO vo = BeanUtil.copyProperties(agreement, AgreementDetailVO.class);
        AgreementStatusEnum statusEnum = vo.getStatus();
        if (statusEnum != null){
            vo.setStatusCode(statusEnum.getCode());
            vo.setStatusText(statusEnum.getName());
        }

        House house = houseService.getById(agreement.getHouseId());
        if (house != null) {
            vo.setHouseTitle(house.getTitle());
            vo.setHouseAddress(house.getAddress());
        }

        SysUser landlord = sysUserService.getById(agreement.getLandlordId());
        if (landlord != null) {
            vo.setLandlordName(StrUtil.isNotBlank(landlord.getRealName()) ? landlord.getRealName() : landlord.getNickname());
            vo.setLandlordMobile(landlord.getMobile());
        }

        SysUser tenant = sysUserService.getById(agreement.getTenantId());
        if (tenant != null) {
            vo.setTenantName(StrUtil.isNotBlank(tenant.getRealName()) ? tenant.getRealName() : tenant.getNickname());
            vo.setTenantMobile(tenant.getMobile());
        }

        if (StrUtil.isBlank(agreement.getContent())) {
            vo.setContent(sanitizeHtml(renderAgreementContent(agreement, house, landlord, tenant)));
        } else {
            // XSS 防护：过滤危险标签和属性
            vo.setContent(sanitizeHtml(vo.getContent()));
        }

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void tenantSign(Long id, String signUrl) {
        // 使用 CAS 条件更新防止并发竞态
        LambdaUpdateWrapper<Agreement> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Agreement::getId, id)
                .eq(Agreement::getStatus, AgreementStatusEnum.WAIT_TENANT_SIGN)
                .set(Agreement::getTenantSign, signUrl)
                .set(Agreement::getTenantSignTime, LocalDateTime.now())
                .set(Agreement::getStatus, AgreementStatusEnum.WAIT_LANDLORD_SIGN)
                .set(Agreement::getUpdateTime, LocalDateTime.now());

        // 校验签署截止时间
        Agreement agreement = this.getById(id);
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }
        if (!agreement.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }
        if (agreement.getSignDeadline() != null && LocalDateTime.now().isAfter(agreement.getSignDeadline())) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "签署已超时，合同已失效");
        }

        // CAS 更新：只有状态为 WAIT_TENANT_SIGN 时才能更新
        boolean updated = this.update(updateWrapper);
        if (!updated) {
            // 更新失败，可能已被其他操作修改
            Agreement current = this.getById(id);
            if (current == null) {
                throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
            }
            if (current.getStatus() != AgreementStatusEnum.WAIT_TENANT_SIGN) {
                throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可租客签署，请刷新页面");
            }
            throw new BusinessException(ResultCode.SYSTEM_BUSY, "操作繁忙，请重试");
        }

        // 更新签署截止时间
        LocalDateTime deadline = LocalDateTime.now().plusHours(WAIT_LANDLORD_SIGN_HOURS);
        this.lambdaUpdate()
                .eq(Agreement::getId, id)
                .set(Agreement::getSignDeadline, deadline)
                .update();

        agreementTimeoutProducer.sendTimeoutCheckAfterCommit(id, deadline);
        sendAgreementMessage(
                agreement.getLandlordId(),
                BIZ_TYPE_AGREEMENT_TENANT_SIGNED,
                id,
                "租客已签署合同",
                "租客已完成签署，合同编号 " + agreement.getContractNo() + "，请尽快签署。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void landlordSign(Long id, String signUrl) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        if (!agreement.getLandlordId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        // 状态必须是 待房东签(1)
        if (agreement.getStatus() != AgreementStatusEnum.WAIT_LANDLORD_SIGN) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可房东签署");
        }

        // 校验签署截止时间是否已过期
        if (agreement.getSignDeadline() != null && LocalDateTime.now().isAfter(agreement.getSignDeadline())) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "签署已超时，合同已失效");
        }

        // 再次加锁校验房源 (防止签署瞬间被其他人抢占 - 虽然状态流转通常能保证，但双重保险)
        RLock lock = redissonClient.getLock("lock:agreement:house:" + agreement.getHouseId());
        try {
            if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                // 检查房源是否已被租出 (虽然之前申请时检查过，但可能被其他渠道租出)
                House house = houseService.getById(agreement.getHouseId());
                if (house.getStatus() == HouseStatusEnum.RENTED) {
                    throw new BusinessException(ResultCode.HOUSE_STATUS_ERROR, "房源已租出，签署失败");
                }

                agreement.setLandlordSign(signUrl);
                agreement.setLandlordSignTime(LocalDateTime.now());
                agreement.setEffectiveTime(LocalDateTime.now());
                agreement.setStatus(AgreementStatusEnum.EFFECTIVE); // -> 生效
                agreement.setSignDeadline(null);
                this.updateById(agreement);

                // 1. 更新房源状态 -> RENTED
                house.setStatus(HouseStatusEnum.RENTED);
                houseService.updateById(house);

                // 2. 生成账单 (押金 + 首月租金)
                PayMethodRule payRule = parsePayMethodRule(agreement.getPayMethod());
                rentBillService.createDepositBill(agreement);
                String billMonth = agreement.getStartDate().format(DatePattern.NORM_MONTH_FORMATTER); // yyyy-MM
                rentBillService.createRentBill(agreement, agreement.getStartDate(), billMonth, payRule.payMonths);

                // 3. 取消该房源未来的待处理预约（合同生效后房源已租出）
                cancelFutureAppointments(house.getId(), agreement.getId());

            } else {
                throw new BusinessException(ResultCode.SYSTEM_BUSY);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            if (lock.isHeldByCurrentThread()) lock.unlock();
        }
        sendAgreementMessage(
                agreement.getTenantId(),
                BIZ_TYPE_AGREEMENT_LANDLORD_SIGNED,
                agreement.getId(),
                "合同已生效",
                "房东已完成签署，合同编号 " + agreement.getContractNo() + "，合同已生效。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }

        if (!agreement.getLandlordId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        // 校验签署截止时间是否已过期
        if (agreement.getSignDeadline() != null && LocalDateTime.now().isAfter(agreement.getSignDeadline())) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "签署已超时，合同已失效");
        }

        // CAS 条件更新：只有状态为 WAIT_SIGN 时才能审批通过
        LocalDateTime deadline = LocalDateTime.now().plusHours(WAIT_TENANT_SIGN_HOURS);
        boolean updated = this.lambdaUpdate()
                .eq(Agreement::getId, id)
                .eq(Agreement::getStatus, AgreementStatusEnum.WAIT_SIGN)
                .set(Agreement::getStatus, AgreementStatusEnum.WAIT_TENANT_SIGN)
                .set(Agreement::getSignDeadline, deadline)
                .set(Agreement::getUpdateTime, LocalDateTime.now())
                .update();

        if (!updated) {
            Agreement current = this.getById(id);
            if (current == null) {
                throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
            }
            if (current.getStatus() != AgreementStatusEnum.WAIT_SIGN) {
                throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可审批，请刷新页面");
            }
            throw new BusinessException(ResultCode.SYSTEM_BUSY, "操作繁忙，请重试");
        }

        agreementTimeoutProducer.sendTimeoutCheckAfterCommit(id, deadline);
        sendAgreementMessage(
                agreement.getTenantId(),
                BIZ_TYPE_AGREEMENT_APPROVED,
                id,
                "合同已通过审批",
                "房东已同意签约，合同编号 " + agreement.getContractNo() + "，请尽快签署。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }

        if (!agreement.getLandlordId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        if (agreement.getStatus().getCode() >= AgreementStatusEnum.EFFECTIVE.getCode()) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "已生效/结束合同不可拒绝");
        }

        // CAS 条件更新：只有未生效的合同才能拒绝
        boolean updated = this.lambdaUpdate()
                .eq(Agreement::getId, id)
                .lt(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE)
                .set(Agreement::getStatus, AgreementStatusEnum.INVALID)
                .set(Agreement::getUpdateTime, LocalDateTime.now())
                .update();

        if (!updated) {
            Agreement current = this.getById(id);
            if (current == null) {
                throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
            }
            if (current.getStatus().getCode() >= AgreementStatusEnum.EFFECTIVE.getCode()) {
                throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "合同状态已变更，无法拒绝");
            }
            throw new BusinessException(ResultCode.SYSTEM_BUSY, "操作繁忙，请重试");
        }

        sendAgreementMessage(
                agreement.getTenantId(),
                BIZ_TYPE_AGREEMENT_REJECTED,
                id,
                "合同被拒绝",
                "房东已拒绝签约申请，合同编号 " + agreement.getContractNo() + "。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }

        if (!agreement.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        // CAS 条件更新：只有 WAIT_SIGN 或 WAIT_TENANT_SIGN 状态才能取消
        boolean updated = this.lambdaUpdate()
                .eq(Agreement::getId, id)
                .in(Agreement::getStatus, AgreementStatusEnum.WAIT_SIGN, AgreementStatusEnum.WAIT_TENANT_SIGN)
                .set(Agreement::getStatus, AgreementStatusEnum.INVALID)
                .set(Agreement::getUpdateTime, LocalDateTime.now())
                .update();

        if (!updated) {
            Agreement current = this.getById(id);
            if (current == null) {
                throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
            }
            if (current.getStatus() != AgreementStatusEnum.WAIT_SIGN
                    && current.getStatus() != AgreementStatusEnum.WAIT_TENANT_SIGN) {
                throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可取消");
            }
            throw new BusinessException(ResultCode.SYSTEM_BUSY, "操作繁忙，请重试");
        }

        sendAgreementMessage(
                agreement.getLandlordId(),
                BIZ_TYPE_AGREEMENT_CANCELLED,
                id,
                "合同申请已取消",
                "租客已取消签约申请，合同编号 " + agreement.getContractNo() + "。"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminateAgreement(Long id, TerminateDTO dto) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);

        // 仅管理员可操作
        // if (!UserContext.isAdmin()) ... (假设 Controller 层校验)

        if (agreement.getStatus() != AgreementStatusEnum.EFFECTIVE) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "仅生效中合同可解约");
        }

        agreement.setStatus(AgreementStatusEnum.TERMINATED);
        agreement.setTerminateReason(dto.getTerminateReason());
        agreement.setTerminateTime(LocalDateTime.now());
        this.updateById(agreement);

        // 联动房源状态：如果当前是 已租出，则恢复为 已发布
        // 注意：如果房东已经手动下架了(OFF_SHELF)，则不应该改为PUBLISHED
        House house = houseService.getById(agreement.getHouseId());
        if (house != null && house.getStatus() == HouseStatusEnum.RENTED) {
            house.setStatus(HouseStatusEnum.PUBLISHED);
            houseService.updateById(house);
        }

        // 作废未支付账单（不含押金）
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

        // 幂等更新：仍在流程中(0/1/2) 且 sign_deadline <= now 才能作废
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

        // 1. 查询待处理 ID 列表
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

        // 2. 逐个执行单条更新（保证幂等和单条事务隔离）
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
                .ne(RentBill::getBillType, (byte) 2) // 不含押金
                .set(RentBill::getStatus, BillStatusEnum.INVALID)
                .update();
        if (updated) {
            log.info("[AGREEMENT-BILL-VOID] 作废未支付账单: agreementId={}", agreementId);
        }
    }

    private void sendAgreementMessage(Long receiverId, String bizType, Long agreementId, String title, String content) {
        if (receiverId == null || agreementId == null) {
            return;
        }
        Agreement agreement = this.getById(agreementId);
        if (agreement == null) {
            return;
        }
        long existed = sysMessageService.lambdaQuery()
                .eq(SysMessage::getUserId, receiverId)
                .eq(SysMessage::getBizType, bizType)
                .eq(SysMessage::getBizId, agreementId)
                .count();
        if (existed > 0) {
            return;
        }

        String detail = buildAgreementNotifyDetail(agreement);
        String fullContent = content + (detail.isEmpty() ? "" : " " + detail);

        SysMessage message = new SysMessage();
        message.setId(IdUtil.getSnowflakeNextId());
        message.setUserId(receiverId);
        message.setTitle(title);
        message.setContent(fullContent);
        message.setType(MessageTypeEnum.AGREEMENT);
        message.setBizType(bizType);
        message.setBizId(agreementId);
        message.setIsRead((byte) 0);

        boolean saved = sysMessageService.save(message);
        if (!saved) {
            return;
        }

        Runnable publishAction = () -> agreementMessagePublisher.publish(message.getId());
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publishAction.run();
                }
            });
        } else {
            publishAction.run();
        }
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

    private static class PayMethodRule {
        private final int depositMonths;
        private final int payMonths;

        private PayMethodRule(int depositMonths, int payMonths) {
            this.depositMonths = depositMonths;
            this.payMonths = payMonths;
        }
    }

    private String renderAgreementContent(Agreement agreement, House house, SysUser landlord, SysUser tenant) {
        String template = loadAgreementTemplate();
        Map<String, String> values = new HashMap<>();
        values.put("contractNo", safe(agreement.getContractNo()));
        values.put("landlordName", safe(getUserName(landlord)));
        values.put("landlordIdCard", safe(landlord != null ? landlord.getIdCard() : null));
        values.put("tenantName", safe(getUserName(tenant)));
        values.put("tenantIdCard", safe(tenant != null ? tenant.getIdCard() : null));
        values.put("houseAddress", safe(house != null ? house.getAddress() : null));
        values.put("startDate", agreement.getStartDate() != null ? agreement.getStartDate().toString() : "");
        values.put("endDate", agreement.getEndDate() != null ? agreement.getEndDate().toString() : "");
        values.put("rentMoney", agreement.getRentMoney() != null ? agreement.getRentMoney().toPlainString() : "");
        values.put("depositMoney", agreement.getDepositMoney() != null ? agreement.getDepositMoney().toPlainString() : "");
        values.put("payMethod", formatPayMethod(agreement.getPayMethod()));
        values.put("payDay", agreement.getPayDay() != null ? agreement.getPayDay().toString() : "");
        values.put("landlordSignImg", buildSignImg(agreement.getLandlordSign()));
        values.put("tenantSignImg", buildSignImg(agreement.getTenantSign()));
        values.put("landlordSignTime", formatDateTime(agreement.getLandlordSignTime()));
        values.put("tenantSignTime", formatDateTime(agreement.getTenantSignTime()));

        String content = template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            content = content.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return content;
    }

    private String loadAgreementTemplate() {
        if (agreementTemplate != null) {
            return agreementTemplate;
        }
        synchronized (AgreementServiceImpl.class) {
            if (agreementTemplate != null) {
                return agreementTemplate;
            }
            try (InputStream input = AgreementServiceImpl.class.getClassLoader()
                    .getResourceAsStream("templates/agreement_template.html")) {
                if (input == null) {
                    agreementTemplate = "";
                } else {
                    agreementTemplate = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
            } catch (Exception e) {
                log.error("加载合同模板失败", e);
                agreementTemplate = "";
            }
            return agreementTemplate;
        }
    }

    private String buildSignImg(String signUrl) {
        if (StrUtil.isBlank(signUrl)) {
            return "";
        }
        return "<img src=\"" + signUrl + "\" alt=\"sign\" />";
    }

    private String formatDateTime(LocalDateTime time) {
        return time != null ? DATE_TIME_FORMATTER.format(time) : "";
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String getUserName(SysUser user) {
        if (user == null) {
            return "";
        }
        return StrUtil.isNotBlank(user.getRealName()) ? user.getRealName() : user.getNickname();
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

    @Override
    public byte[] exportAgreement(Long id) {
        Agreement agreement = this.getById(id);
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }

        // 查询关联数据
        House house = houseService.getById(agreement.getHouseId());
        SysUser landlord = sysUserService.getById(agreement.getLandlordId());
        SysUser tenant = sysUserService.getById(agreement.getTenantId());

        // 构建导出数据
        List<Map<String, Object>> rows = new ArrayList<>();
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("合同编号", agreement.getContractNo());
        row.put("房源标题", house != null ? house.getTitle() : "");
        row.put("房源地址", house != null ? house.getAddress() : "");
        row.put("租客", tenant != null ? (StrUtil.isNotBlank(tenant.getRealName()) ? tenant.getRealName() : tenant.getNickname()) : "");
        row.put("房东", landlord != null ? (StrUtil.isNotBlank(landlord.getRealName()) ? landlord.getRealName() : landlord.getNickname()) : "");
        row.put("月租金", agreement.getRentMoney() != null ? agreement.getRentMoney().toPlainString() : "");
        row.put("押金", agreement.getDepositMoney() != null ? agreement.getDepositMoney().toPlainString() : "");
        row.put("付款方式", formatPayMethod(agreement.getPayMethod()));
        row.put("租期开始", agreement.getStartDate() != null ? agreement.getStartDate().format(dateFormatter) : "");
        row.put("租期结束", agreement.getEndDate() != null ? agreement.getEndDate().format(dateFormatter) : "");
        row.put("状态", agreement.getStatus() != null ? agreement.getStatus().getName() : "");
        row.put("创建时间", agreement.getCreateTime() != null ? agreement.getCreateTime().format(dateTimeFormatter) : "");
        rows.add(row);

        // 导出 Excel
        try (ExcelWriter writer = ExcelUtil.getWriter(true);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            writer.write(rows, true);
            writer.flush(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("导出合同失败", e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "导出失败");
        }
    }

    /**
     * XSS 防护：过滤危险的 HTML 标签和属性
     * @param html 原始 HTML
     * @return 安全的 HTML
     */
    private String sanitizeHtml(String html) {
        if (StrUtil.isBlank(html)) {
            return html;
        }
        // 移除 script 标签及其内容
        String result = ReUtil.delAll("<script[^>]*>.*?</script>", html);
        // 移除 style 标签及其内容
        result = ReUtil.delAll("<style[^>]*>.*?</style>", result);
        // 移除 iframe 标签
        result = ReUtil.delAll("<iframe[^>]*>.*?</iframe>", result);
        // 移除 object/embed 标签
        result = ReUtil.delAll("<object[^>]*>.*?</object>", result);
        result = ReUtil.delAll("<embed[^>]*>", result);
        // 移除危险的事件属性 (onclick, onerror, onload, etc.)
        result = result.replaceAll("(?i)\\s+on\\w+\\s*=\\s*[\"'][^\"']*[\"']", "");
        result = result.replaceAll("(?i)\\s+on\\w+\\s*=\\s*[^\\s>]+", "");
        // 移除 javascript: 协议
        result = result.replaceAll("(?i)javascript\\s*:", "");
        // 移除 data: 协议 (可能用于 XSS)
        result = result.replaceAll("(?i)data\\s*:", "");
        return result;
    }

    /**
     * 取消房源未来的待处理预约（合同生效后调用）
     * 当房源被租出时，需要取消所有待确认和已确认的预约
     * 通过 AppointmentService 解耦，避免直接操作预约表
     *
     * @param houseId      房源ID
     * @param agreementId  生效的合同ID（用于日志）
     */
    private void cancelFutureAppointments(Long houseId, Long agreementId) {
        if (houseId == null) {
            return;
        }
        // 委托给 AppointmentService 处理，解耦模块间依赖
        int cancelledCount = appointmentService.cancelAppointmentsByHouseRented(
                houseId, "房源已租出，预约自动取消", (byte) 0);
        log.info("[AGREEMENT-CANCEL-APPOINTMENTS] 合同生效，取消预约: agreementId={}, houseId={}, cancelledCount={}",
                agreementId, houseId, cancelledCount);
    }
}
