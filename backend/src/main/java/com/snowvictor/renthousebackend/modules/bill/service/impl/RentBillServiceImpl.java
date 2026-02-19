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
import com.snowvictor.renthousebackend.common.publisher.BillOverdueProducer;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.bill.dto.AdminBillPageQueryDTO;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
     * 租客分页查询自己的账单列表
     *
     * @param pageQuery 分页参数
     * @param status    账单状态过滤
     * @return 包含房源标题的账单视图对象分页
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createRepairBill(com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder repairOrder,
                                 BigDecimal tenantAmount) {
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

        try {
            this.save(bill);
            // 发送逾期检测延迟消息
            billOverdueProducer.sendOverdueCheckAfterCommit(bill.getId(), bill.getDueDate());
        } catch (DuplicateKeyException e) {
            log.warn("维修账单生成失败，可能已存在: orderNo={}", repairOrder.getOrderNo());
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
        if (bill.getStatus() == BillStatusEnum.PAID) {
            throw new BusinessException(ResultCode.BILL_ALREADY_PAID);
        }
        if (bill.getStatus() == BillStatusEnum.INVALID || bill.getStatus() == BillStatusEnum.OVERDUE) {
            throw new BusinessException(ResultCode.BILL_INVALID);
        }
        
        // 金额校验（如果前端传了金额，需要匹配）
        if (dto.getPayAmount() != null && bill.getTotalAmount() != null
                && dto.getPayAmount().compareTo(bill.getTotalAmount()) != 0) {
            throw new BusinessException(ResultCode.BILL_AMOUNT_ERROR);
        }
        
        // 2. 更新账单状态为“已支付”
        bill.setStatus(BillStatusEnum.PAID);
        bill.setPayTime(LocalDateTime.now());
        bill.setPaidAmount(bill.getTotalAmount()); 
        this.updateById(bill);
        
        // 3. 生成支付流水记录（凭证）
        PaymentRecord record = new PaymentRecord();
        record.setId(IdUtil.getSnowflakeNextId());
        record.setPayNo("P" + IdUtil.getSnowflakeNextIdStr()); // 生成支付流水号
        record.setBillId(bill.getId());
        record.setAgreementId(bill.getAgreementId());
        record.setPayerId(bill.getTenantId());
        record.setPayeeId(bill.getLandlordId());
        record.setPayAmount(bill.getTotalAmount());
        record.setPayType(dto.getPayType().byteValue()); // 支付方式：微信、支付宝、余额等
        record.setStatus((byte) 1); // 支付状态：1-成功
        record.setPayTime(LocalDateTime.now());
        record.setCreateTime(LocalDateTime.now());
        
        paymentRecordService.save(record);
        
        log.info("账单支付成功: billNo={}, amount={}", bill.getBillNo(), bill.getTotalAmount());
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
        // 查询已到期但仍是待支付状态的账单
        List<RentBill> overdueBills = this.lambdaQuery()
                .eq(RentBill::getStatus, BillStatusEnum.WAIT_PAY)
                .lt(RentBill::getDueDate, LocalDate.now())
                .last("LIMIT " + batchSize)
                .list();

        if (overdueBills.isEmpty()) {
            return 0;
        }

        List<Long> billIds = overdueBills.stream().map(RentBill::getId).toList();
        this.lambdaUpdate()
                .in(RentBill::getId, billIds)
                .set(RentBill::getStatus, BillStatusEnum.OVERDUE)
                .update();

        log.info("批量标记逾期账单: count={}", billIds.size());
        return billIds.size();
    }
}
