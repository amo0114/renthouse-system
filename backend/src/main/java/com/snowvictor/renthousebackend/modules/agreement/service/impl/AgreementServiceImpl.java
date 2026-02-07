package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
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
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
    private final RentBillService rentBillService;
    private final RedissonClient redissonClient;
    private final SysUserService sysUserService;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static volatile String agreementTemplate;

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
                LambdaQueryWrapper<Agreement> checkWrapper = new LambdaQueryWrapper<>();
                checkWrapper.eq(Agreement::getHouseId, houseId)
                        .in(Agreement::getStatus,
                                AgreementStatusEnum.WAIT_SIGN,
                                AgreementStatusEnum.WAIT_TENANT_SIGN,
                                AgreementStatusEnum.WAIT_LANDLORD_SIGN,
                                AgreementStatusEnum.EFFECTIVE)
                        .le(Agreement::getStartDate, dto.getEndDate())
                        .ge(Agreement::getEndDate, dto.getStartDate());

                if (this.count(checkWrapper) > 0) {
                    throw new BusinessException(ResultCode.PARAM_ERROR, "该房源在指定日期内已被预订或租出");
                }

                // 4. 创建合同
                Agreement agreement = BeanUtil.copyProperties(dto, Agreement.class);
                agreement.setId(IdUtil.getSnowflakeNextId());
                agreement.setContractNo("CN" + IdUtil.getSnowflakeNextIdStr()); // 简单生成
                agreement.setTenantId(userId);
                agreement.setLandlordId(house.getLandlordId());
                agreement.setPayMethod(payMethod);
                agreement.setDepositMoney(depositMoney);
                agreement.setStatus(AgreementStatusEnum.WAIT_SIGN); // 待签署(0)
                // 暂时不设置 content, template 可在详情查询时动态生成

                this.save(agreement);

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

        Map<Long, String> houseMap = houseService.listByIds(houseIds).stream()
                .collect(Collectors.toMap(House::getId, House::getTitle));
        Map<Long, String> userMap = sysUserService.listByIds(distinctUserIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> StrUtil.isNotBlank(u.getRealName()) ? u.getRealName() : u.getNickname()));

        return page.convert(a -> {
            AgreementPageVO vo = BeanUtil.copyProperties(a, AgreementPageVO.class);
            vo.setHouseTitle(houseMap.getOrDefault(a.getHouseId(), "未知房源"));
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
            vo.setContent(renderAgreementContent(agreement, house, landlord, tenant));
        }

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void tenantSign(Long id, String signUrl) {
        Agreement agreement = this.getById(id);
        if (agreement == null) throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        
        if (!agreement.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.AGREEMENT_NO_PERMISSION);
        }

        // 状态必须是 待租客签(2)
        if (agreement.getStatus() != AgreementStatusEnum.WAIT_TENANT_SIGN) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "当前状态不可租客签署");
        }

        agreement.setTenantSign(signUrl);
        agreement.setTenantSignTime(LocalDateTime.now());
        agreement.setStatus(AgreementStatusEnum.WAIT_LANDLORD_SIGN); // -> 待房东签
        this.updateById(agreement);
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
                this.updateById(agreement);

                // 1. 更新房源状态 -> RENTED
                house.setStatus(HouseStatusEnum.RENTED);
                houseService.updateById(house);

                // 2. 生成账单 (押金 + 首月租金)
                PayMethodRule payRule = parsePayMethodRule(agreement.getPayMethod());
                rentBillService.createDepositBill(agreement);
                String billMonth = agreement.getStartDate().format(DatePattern.NORM_MONTH_FORMATTER); // yyyy-MM
                rentBillService.createRentBill(agreement, agreement.getStartDate(), billMonth, payRule.payMonths);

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

        agreement.setStatus(AgreementStatusEnum.WAIT_TENANT_SIGN);
        this.updateById(agreement);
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
}
