package com.snowvictor.renthousebackend.modules.bill.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.common.notification.NotificationRequest;
import com.snowvictor.renthousebackend.modules.bill.publisher.BillOverdueProducer;
import com.snowvictor.renthousebackend.modules.bill.context.DepositBillContext;
import com.snowvictor.renthousebackend.modules.bill.context.RentBillContext;
import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.bill.dto.AdminBillPageQueryDTO;
import com.snowvictor.renthousebackend.modules.bill.dto.DepositRefundDTO;
import com.snowvictor.renthousebackend.modules.bill.dto.BillPayDTO;
import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.bill.service.PaymentRecordService;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.bill.vo.AdminBillPageVO;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * <p>
 * 租金账单表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RentBillServiceImpl extends ServiceImpl<RentBillMapper, RentBill> implements RentBillService {

    private final PaymentRecordService paymentRecordService;
    private final HouseService houseService;
    private final SysUserService sysUserService;
    private final BillOverdueProducer billOverdueProducer;
    private final RedissonClient redissonClient;
    private final NotificationAppService notificationAppService;
    private final AgreementMapper agreementMapper;

    /**
     * 创建押金账单
     * 在合同签署或生效时调用，为合同生成一笔押金记录
     *
     * @param agreement 租房合同信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createDepositBill(Agreement agreement) {
        // 如果合同中没有押金或押金为0，则无需生成账单
        if (agreement.getDepositMoney() == null || agreement.getDepositMoney().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        
        RentBill bill = new RentBill();
        bill.setId(IdUtil.getSnowflakeNextId());
        bill.setBillNo("B" + IdUtil.getSnowflakeNextIdStr()); // 生成唯一的账单编号
        bill.setAgreementId(agreement.getId());
        bill.setHouseId(agreement.getHouseId());
        bill.setTenantId(agreement.getTenantId());
        bill.setLandlordId(agreement.getLandlordId());
        bill.setBillType((byte) 2); // 账单类型：2-押金
        bill.setBillMonth("押金");
        bill.setTotalAmount(agreement.getDepositMoney());
        bill.setRentAmount(BigDecimal.ZERO);
        bill.setDueDate(agreement.getStartDate()); // 押金通常在租期开始日应付
        bill.setStatus(BillStatusEnum.WAIT_PAY); // 初始状态：待支付

        try {
            this.save(bill);
            // 发送逾期检测延迟消息
            billOverdueProducer.sendOverdueCheckAfterCommit(bill.getId(), bill.getDueDate());
        } catch (DuplicateKeyException e) {
            // 防止重复生成（通常由数据库唯一索引触发，如合同+月份+类型）
            log.warn("押金账单已存在，跳过: agreementId={}", agreement.getId());
        }
    }

    /**
     * 创建押金账单（基于上下文，避免回查数据库）
     *
     * @param context 押金账单创建上下文
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createDepositBill(DepositBillContext context) {
        // 如果押金为0，则无需生成账单
        if (context.getDepositMoney() == null || context.getDepositMoney().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        RentBill bill = new RentBill();
        bill.setId(IdUtil.getSnowflakeNextId());
        bill.setBillNo("B" + IdUtil.getSnowflakeNextIdStr());
        bill.setAgreementId(context.getAgreementId());
        bill.setHouseId(context.getHouseId());
        bill.setTenantId(context.getTenantId());
        bill.setLandlordId(context.getLandlordId());
        bill.setBillType((byte) 2); // 账单类型：2-押金
        bill.setBillMonth("押金");
        bill.setTotalAmount(context.getDepositMoney());
        bill.setRentAmount(BigDecimal.ZERO);
        bill.setDueDate(context.getStartDate());
        bill.setStatus(BillStatusEnum.WAIT_PAY);

        try {
            this.save(bill);
            billOverdueProducer.sendOverdueCheckAfterCommit(bill.getId(), bill.getDueDate());
            log.info("押金账单创建成功: agreementId={}, billId={}", context.getAgreementId(), bill.getId());
        } catch (DuplicateKeyException e) {
            log.warn("押金账单已存在，跳过: agreementId={}", context.getAgreementId());
        }
    }

    /**
     * 创建租金账单
     *
     * @param agreement 合同信息
     * @param dueDate   应付日期
     * @param billMonth 账单所属月份 (yyyy-MM)
     * @param payMonths 支付月数（如押一付三，则生成一笔包含3个月租金的账单）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createRentBill(Agreement agreement, LocalDate dueDate, String billMonth, int payMonths) {
        RentBill bill = new RentBill();
        bill.setId(IdUtil.getSnowflakeNextId());
        bill.setBillNo("B" + IdUtil.getSnowflakeNextIdStr());
        bill.setAgreementId(agreement.getId());
        bill.setHouseId(agreement.getHouseId());
        bill.setTenantId(agreement.getTenantId());
        bill.setLandlordId(agreement.getLandlordId());
        bill.setBillType((byte) 1); // 账单类型：1-月租
        bill.setBillMonth(billMonth);
        bill.setRentAmount(agreement.getRentMoney());
        // 总金额 = 月租金 * 支付月数
        bill.setTotalAmount(agreement.getRentMoney().multiply(BigDecimal.valueOf(payMonths)));
        bill.setDueDate(dueDate);
        bill.setStatus(BillStatusEnum.WAIT_PAY);

        try {
            this.save(bill);
            // 发送逾期检测延迟消息
            billOverdueProducer.sendOverdueCheckAfterCommit(bill.getId(), dueDate);
        } catch (DuplicateKeyException e) {
            log.warn("账单已存在，跳过: agreementId={}, month={}", agreement.getId(), billMonth);
        }
    }

    /**
     * 创建租金账单（基于上下文，避免回查数据库）
     *
     * @param context   租金账单创建上下文
     * @param billMonth 账单所属月份 (yyyy-MM)
     * @param payMonths 支付月数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createRentBill(RentBillContext context, String billMonth, int payMonths) {
        RentBill bill = new RentBill();
        bill.setId(IdUtil.getSnowflakeNextId());
        bill.setBillNo("B" + IdUtil.getSnowflakeNextIdStr());
        bill.setAgreementId(context.getAgreementId());
        bill.setHouseId(context.getHouseId());
        bill.setTenantId(context.getTenantId());
        bill.setLandlordId(context.getLandlordId());
        bill.setBillType((byte) 1); // 账单类型：1-月租
        bill.setBillMonth(billMonth);
        bill.setRentAmount(context.getRentMoney());
        bill.setTotalAmount(context.getRentMoney().multiply(BigDecimal.valueOf(payMonths)));
        bill.setDueDate(context.getStartDate());
        bill.setStatus(BillStatusEnum.WAIT_PAY);

        try {
            this.save(bill);
            billOverdueProducer.sendOverdueCheckAfterCommit(bill.getId(), context.getStartDate());
            log.info("租金账单创建成功: agreementId={}, billMonth={}, billId={}",
                    context.getAgreementId(), billMonth, bill.getId());
        } catch (DuplicateKeyException e) {
            log.warn("账单已存在，跳过: agreementId={}, month={}", context.getAgreementId(), billMonth);
        }
    }

    /**
     * 租客分页查询自己的账单列表
     *
     * @param pageQuery 分页参数
     * @param status    账单状态过滤
     * @return 包含房源标题的账单视图对象分页
     */
    /**
     * 创建维修费账单
     * 使用 biz_id 关联报修工单，解决同合同同月多笔维修费唯一键冲突问题
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createRepairBill(com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder repairOrder,
                                 BigDecimal tenantAmount) {
        // 参数校验
        if (tenantAmount == null || tenantAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("维修费用无效，跳过账单生成: orderNo={}, amount={}", repairOrder.getOrderNo(), tenantAmount);
            return;
        }

        RentBill bill = new RentBill();
        bill.setId(IdUtil.getSnowflakeNextId());
        bill.setBillNo("B" + IdUtil.getSnowflakeNextIdStr());
        bill.setAgreementId(repairOrder.getAgreementId());
        bill.setHouseId(repairOrder.getHouseId());
        bill.setTenantId(repairOrder.getUserId());
        bill.setLandlordId(repairOrder.getLandlordId());
        bill.setBillType((byte) 4); // 4-其他 (也可以定义专门的维修类型)
        bill.setBillMonth(LocalDateTime.now().format(DatePattern.NORM_MONTH_FORMATTER));
        bill.setTotalAmount(tenantAmount);
        bill.setRentAmount(BigDecimal.ZERO);
        bill.setDueDate(LocalDate.now().plusDays(3)); // 默认3天内支付
        bill.setStatus(BillStatusEnum.WAIT_PAY);
        bill.setOtherFee(tenantAmount);
        bill.setOtherRemark("维修费: " + repairOrder.getTitle());
        bill.setBizId(repairOrder.getId()); // 关联报修工单ID，用于唯一性标识

        try {
            this.save(bill);
            // 发送逾期检测延迟消息
            billOverdueProducer.sendOverdueCheckAfterCommit(bill.getId(), bill.getDueDate());
            log.info("维修账单生成成功: billNo={}, orderNo={}, amount={}",
                    bill.getBillNo(), repairOrder.getOrderNo(), tenantAmount);
        } catch (DuplicateKeyException e) {
            // 如果仍发生唯一键冲突，记录告警并补偿
            log.error("维修账单生成失败（唯一键冲突）: orderNo={}, agreementId={}, bizId={}",
                    repairOrder.getOrderNo(), repairOrder.getAgreementId(), repairOrder.getId());
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "维修账单生成失败，请联系管理员");
        }
    }

    @Override
    public IPage<RentBillPageVO> queryBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId) {
        Long userId = UserContext.getRequiredUserId();
        Page<RentBill> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        
        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RentBill::getTenantId, userId) // 仅查当前用户的账单
               .eq(agreementId != null, RentBill::getAgreementId, agreementId)
               .eq(agreementId == null && houseId != null, RentBill::getHouseId, houseId)
               .eq(status != null, RentBill::getStatus, status)
               .orderByDesc(RentBill::getCreateTime);
               
        Page<RentBill> billPage = this.page(page, wrapper);
        
        // 批量获取房源ID，用于补充房源标题信息
        List<Long> houseIds = billPage.getRecords().stream().map(RentBill::getHouseId).distinct().toList();
        if (houseIds.isEmpty()) {
            return billPage.convert(b -> BeanUtil.copyProperties(b, RentBillPageVO.class));
        }

        // 批量查询房源信息并转为Map，避免在循环中单次查询数据库（C+1问题）
        Map<Long, String> houseMap = houseService.listByIds(houseIds).stream()
                .collect(Collectors.toMap(House::getId, House::getTitle));
                
        return billPage.convert(bill -> {
            RentBillPageVO vo = BeanUtil.copyProperties(bill, RentBillPageVO.class);
            vo.setHouseTitle(houseMap.getOrDefault(bill.getHouseId(), "未知房源"));
            return vo;
        });
    }

    /**
     * 房东分页查询关联房源的账单列表
     */
    @Override
    public IPage<RentBillPageVO> queryLandlordBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId) {
        Long userId = UserContext.getRequiredUserId();

        Page<RentBill> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RentBill::getLandlordId, userId) // 查询作为房东接收的账单
               .eq(agreementId != null, RentBill::getAgreementId, agreementId)
               .eq(agreementId == null && houseId != null, RentBill::getHouseId, houseId)
               .eq(status != null, RentBill::getStatus, status)
               .orderByDesc(RentBill::getCreateTime);

        Page<RentBill> billPage = this.page(page, wrapper);
        List<Long> houseIds = billPage.getRecords().stream().map(RentBill::getHouseId).distinct().toList();
        if (houseIds.isEmpty()) {
            return billPage.convert(b -> BeanUtil.copyProperties(b, RentBillPageVO.class));
        }

        Map<Long, String> houseMap = houseService.listByIds(houseIds).stream()
                .collect(Collectors.toMap(House::getId, House::getTitle));

        return billPage.convert(bill -> {
            RentBillPageVO vo = BeanUtil.copyProperties(bill, RentBillPageVO.class);
            vo.setHouseTitle(houseMap.getOrDefault(bill.getHouseId(), "未知房源"));
            return vo;
        });
    }

    /**
     * 支付账单流程
     * 包含：权限校验、状态校验、更新账单状态、记录流水
     * 支持 WAIT_PAY 和 OVERDUE 状态的账单支付
     *
     * @param id  账单ID
     * @param dto 支付参数（金额、支付方式等）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payBill(Long id, BillPayDTO dto) {
        // 1. 基本校验
        RentBill bill = this.getById(id);
        if (bill == null) throw new BusinessException(ResultCode.BILL_NOT_FOUND);

        // 权限校验：只能支付自己的账单
        if (!bill.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.BILL_NO_PERMISSION);
        }

        // 状态校验：防止重复支付或支付已失效账单
        // 允许 WAIT_PAY 和 OVERDUE 状态支付
        if (bill.getStatus() == BillStatusEnum.PAID) {
            throw new BusinessException(ResultCode.BILL_ALREADY_PAID);
        }
        if (bill.getStatus() != BillStatusEnum.WAIT_PAY && bill.getStatus() != BillStatusEnum.OVERDUE) {
            throw new BusinessException(ResultCode.BILL_INVALID);
        }

        // 金额校验（如果前端传了金额，需要匹配）
        if (dto.getPayAmount() != null && bill.getTotalAmount() != null
                && dto.getPayAmount().compareTo(bill.getTotalAmount()) != 0) {
            throw new BusinessException(ResultCode.BILL_AMOUNT_ERROR);
        }

        // 2. 获取分布式锁，防止并发冲突（支付与作废操作）
        RLock lock = redissonClient.getLock("lock:bill:" + id);
        try {
            if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                // 3. 使用乐观锁更新账单状态为已支付
                boolean updated = this.lambdaUpdate()
                        .eq(RentBill::getId, id)
                        .in(RentBill::getStatus, BillStatusEnum.WAIT_PAY, BillStatusEnum.OVERDUE)
                        .set(RentBill::getStatus, BillStatusEnum.PAID)
                        .set(RentBill::getPayTime, LocalDateTime.now())
                        .set(RentBill::getPaidAmount, bill.getTotalAmount())
                        .update();

                if (!updated) {
                    throw new BusinessException(ResultCode.BILL_INVALID, "账单状态已变更，请刷新后重试");
                }

                // 4. 生成支付流水记录
                PaymentRecord record = new PaymentRecord();
                record.setId(IdUtil.getSnowflakeNextId());
                record.setPayNo("P" + IdUtil.getSnowflakeNextIdStr());
                record.setBillId(bill.getId());
                record.setAgreementId(bill.getAgreementId());
                record.setPayerId(bill.getTenantId());
                record.setPayeeId(bill.getLandlordId());
                record.setPayAmount(bill.getTotalAmount());
                record.setPayType(dto.getPayType().byteValue());
                record.setStatus((byte) 1);
                record.setPayTime(LocalDateTime.now());
                record.setCreateTime(LocalDateTime.now());

                paymentRecordService.save(record);

                log.info("账单支付成功: billNo={}, amount={}, previousStatus={}",
                        bill.getBillNo(), bill.getTotalAmount(), bill.getStatus().getName());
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
    public IPage<AdminBillPageVO> adminPage(AdminBillPageQueryDTO dto) {
        Page<RentBill> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(dto.getBillNo() != null && !dto.getBillNo().isBlank(), RentBill::getBillNo, dto.getBillNo())
               .eq(dto.getBillMonth() != null && !dto.getBillMonth().isBlank(), RentBill::getBillMonth, dto.getBillMonth())
               .eq(dto.getStatus() != null, RentBill::getStatus, dto.getStatus())
               .eq(dto.getBillType() != null, RentBill::getBillType, dto.getBillType())
               .orderByDesc(RentBill::getCreateTime);

        Page<RentBill> billPage = this.page(page, wrapper);
        List<Long> houseIds = billPage.getRecords().stream().map(RentBill::getHouseId).distinct().toList();
        List<Long> tenantIds = billPage.getRecords().stream().map(RentBill::getTenantId).distinct().toList();

        Map<Long, String> houseMap = houseIds.isEmpty()
                ? new HashMap<>()
                : houseService.listByIds(houseIds).stream()
                    .collect(Collectors.toMap(House::getId, House::getTitle));

        Map<Long, SysUser> tenantMap = tenantIds.isEmpty()
                ? new HashMap<>()
                : sysUserService.listByIds(tenantIds).stream()
                    .collect(Collectors.toMap(SysUser::getId, u -> u));

        return billPage.convert(bill -> {
            AdminBillPageVO vo = BeanUtil.copyProperties(bill, AdminBillPageVO.class);
            vo.setHouseTitle(houseMap.getOrDefault(bill.getHouseId(), "未知房源"));
            SysUser tenant = tenantMap.get(bill.getTenantId());
            if (tenant != null) {
                String name = tenant.getRealName() != null ? tenant.getRealName() : tenant.getNickname();
                vo.setTenantName(name);
                vo.setTenantUsername(tenant.getUsername());
            }
            return vo;
        });
    }

    @Override
    public AdminBillPageVO adminDetail(Long id) {
        RentBill bill = this.getById(id);
        if (bill == null) throw new BusinessException(ResultCode.BILL_NOT_FOUND);

        AdminBillPageVO vo = BeanUtil.copyProperties(bill, AdminBillPageVO.class);
        if (bill.getHouseId() != null) {
            House house = houseService.getById(bill.getHouseId());
            if (house != null) vo.setHouseTitle(house.getTitle());
        }
        if (bill.getTenantId() != null) {
            SysUser tenant = sysUserService.getById(bill.getTenantId());
            if (tenant != null) {
                String name = tenant.getRealName() != null ? tenant.getRealName() : tenant.getNickname();
                vo.setTenantName(name);
                vo.setTenantUsername(tenant.getUsername());
            }
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminConfirmPaid(Long id) {
        RentBill bill = this.getById(id);
        if (bill == null) throw new BusinessException(ResultCode.BILL_NOT_FOUND);
        if (bill.getStatus() == BillStatusEnum.PAID) {
            throw new BusinessException(ResultCode.BILL_ALREADY_PAID);
        }
        if (bill.getStatus() == BillStatusEnum.INVALID) {
            throw new BusinessException(ResultCode.BILL_INVALID);
        }

        bill.setStatus(BillStatusEnum.PAID);
        bill.setPayTime(LocalDateTime.now());
        bill.setPaidAmount(bill.getTotalAmount());
        this.updateById(bill);

        PaymentRecord record = new PaymentRecord();
        record.setId(IdUtil.getSnowflakeNextId());
        record.setPayNo("P" + IdUtil.getSnowflakeNextIdStr());
        record.setBillId(bill.getId());
        record.setAgreementId(bill.getAgreementId());
        record.setPayerId(bill.getTenantId());
        record.setPayeeId(bill.getLandlordId());
        record.setPayAmount(bill.getTotalAmount());
        record.setPayType((byte) 4); // 现金
        record.setStatus((byte) 1);
        record.setPayTime(LocalDateTime.now());
        record.setCreateTime(LocalDateTime.now());
        paymentRecordService.save(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminVoidBill(Long id) {
        RentBill bill = this.getById(id);
        if (bill == null) throw new BusinessException(ResultCode.BILL_NOT_FOUND);
        if (bill.getStatus() == BillStatusEnum.PAID) {
            throw new BusinessException(ResultCode.BILL_ALREADY_PAID);
        }
        if (bill.getStatus() == BillStatusEnum.INVALID) {
            return;
        }
        bill.setStatus(BillStatusEnum.INVALID);
        this.updateById(bill);
    }

    @Override
    public int markOverdueBatch(int batchSize) {
        // 查询已到期但仍是待支付状态的账单，同时校验合同是否仍然有效
        // 排除合同已终止/作废/过期的账单
        List<RentBill> overdueBills = this.lambdaQuery()
                .eq(RentBill::getStatus, BillStatusEnum.WAIT_PAY)
                .lt(RentBill::getDueDate, LocalDate.now())
                .last("LIMIT " + batchSize)
                .list();

        if (overdueBills.isEmpty()) {
            return 0;
        }

        List<Long> billIds = new ArrayList<>();
        for (RentBill bill : overdueBills) {
            // 校验合同状态，仅对有效合同的账单标记逾期
            Agreement agreement = agreementMapper.selectById(bill.getAgreementId());
            if (agreement != null && agreement.getStatus() == AgreementStatusEnum.EFFECTIVE) {
                billIds.add(bill.getId());
            } else {
                log.info("[BILL-SKIP-OVERDUE] 跳过无效合同的账单: billId={}, agreementId={}, agreementStatus={}",
                        bill.getId(), bill.getAgreementId(), agreement != null ? agreement.getStatus() : "NULL");
            }
        }

        if (billIds.isEmpty()) {
            return 0;
        }

        this.lambdaUpdate()
                .in(RentBill::getId, billIds)
                .set(RentBill::getStatus, BillStatusEnum.OVERDUE)
                .update();

        log.info("批量标记逾期账单: count={}", billIds.size());
        return billIds.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refundDeposit(Long billId, DepositRefundDTO dto) {
        // 1. 校验账单
        RentBill bill = this.getById(billId);
        if (bill == null) {
            throw new BusinessException(ResultCode.BILL_NOT_FOUND);
        }

        // 2. 权限校验：仅房东可退款
        Long userId = UserContext.getRequiredUserId();
        if (!userId.equals(bill.getLandlordId())) {
            throw new BusinessException(ResultCode.BILL_NO_PERMISSION, "仅房东可退还押金");
        }

        // 3. 校验账单类型为押金
        if (bill.getBillType() != 2) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "仅押金账单支持退款");
        }

        // 4. 幂等校验：不可重复退款
        if (bill.getStatus() == BillStatusEnum.REFUNDED) {
            throw new BusinessException(ResultCode.BILL_ALREADY_REFUNDED, "押金已退还");
        }

        // 5. 校验账单状态为已支付
        if (bill.getStatus() != BillStatusEnum.PAID) {
            throw new BusinessException(ResultCode.BILL_STATUS_ERROR, "押金尚未支付，无法退款");
        }

        // 6. 校验合同状态为已结束（直接查询，避免循环依赖）
        Agreement agreement = agreementMapper.selectById(bill.getAgreementId());
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }
        if (agreement.getStatus() != AgreementStatusEnum.EXPIRED
                && agreement.getStatus() != AgreementStatusEnum.TERMINATED) {
            throw new BusinessException(ResultCode.AGREEMENT_STATUS_ERROR, "合同尚未结束，无法退还押金");
        }

        // 7. 校验退款金额
        if (dto.getRefundAmount().compareTo(bill.getPaidAmount()) > 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "退款金额不能超过已付押金");
        }

        // 8. 获取分布式锁，防止重复退款
        RLock lock = redissonClient.getLock("lock:deposit:refund:" + billId);
        try {
            if (lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                // 9. 更新押金账单状态为已退还
                boolean updated = this.lambdaUpdate()
                        .eq(RentBill::getId, billId)
                        .eq(RentBill::getStatus, BillStatusEnum.PAID)
                        .set(RentBill::getStatus, BillStatusEnum.REFUNDED)
                        .update();

                if (!updated) {
                    throw new BusinessException(ResultCode.BILL_STATUS_ERROR, "押金状态已变更，请刷新后重试");
                }

                // 10. 生成负数退款流水记录
                PaymentRecord record = new PaymentRecord();
                record.setId(IdUtil.getSnowflakeNextId());
                record.setPayNo("R" + IdUtil.getSnowflakeNextIdStr());
                record.setBillId(bill.getId());
                record.setAgreementId(bill.getAgreementId());
                record.setPayerId(bill.getLandlordId());
                record.setPayeeId(bill.getTenantId());
                record.setPayAmount(dto.getRefundAmount().negate()); // 负数表示退款
                record.setPayType((byte) 4); // 现金/转账
                record.setStatus((byte) 2); // 退款状态
                record.setPayTime(LocalDateTime.now());
                record.setCreateTime(LocalDateTime.now());
                record.setRemark(dto.getRemark());
                paymentRecordService.save(record);

                // 11. 发送退款通知给租客
                sendDepositRefundMessage(bill, dto.getRefundAmount());

                log.info("押金退款成功: billId={}, refundAmount={}", billId, dto.getRefundAmount());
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

    private void sendDepositRefundMessage(RentBill bill, BigDecimal refundAmount) {
        String content = "您的押金 " + refundAmount.toPlainString() + " 元已退还，请查收。";
        NotificationRequest request = NotificationRequest.builder()
                .receiverId(bill.getTenantId())
                .title("押金已退还")
                .content(content)
                .type(MessageTypeEnum.BILL.name())
                .bizType("DEPOSIT_REFUND")
                .bizId(bill.getId())
                .build();
        notificationAppService.sendNotification(request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidUnpaidBillsByAgreement(Long agreementId) {
        if (agreementId == null) {
            return;
        }
        boolean updated = this.lambdaUpdate()
                .eq(RentBill::getAgreementId, agreementId)
                .in(RentBill::getStatus, BillStatusEnum.WAIT_PAY, BillStatusEnum.OVERDUE)
                .ne(RentBill::getBillType, (byte) 2)
                .set(RentBill::getStatus, BillStatusEnum.INVALID)
                .update();
        if (updated) {
            log.info("[BILL-VOID] 作废未支付账单: agreementId={}", agreementId);
        }
    }
}
