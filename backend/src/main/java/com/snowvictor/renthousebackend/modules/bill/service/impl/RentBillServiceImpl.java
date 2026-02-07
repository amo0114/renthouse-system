package com.snowvictor.renthousebackend.modules.bill.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.bill.dto.BillPayDTO;
import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.bill.service.PaymentRecordService;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createDepositBill(Agreement agreement) {
        if (agreement.getDepositMoney() == null || agreement.getDepositMoney().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        RentBill bill = new RentBill();
        bill.setId(IdUtil.getSnowflakeNextId());
        bill.setBillNo("B" + IdUtil.getSnowflakeNextIdStr());
        bill.setAgreementId(agreement.getId());
        bill.setHouseId(agreement.getHouseId());
        bill.setTenantId(agreement.getTenantId());
        bill.setLandlordId(agreement.getLandlordId());
        bill.setBillType((byte) 2); // 押金
        bill.setBillMonth("押金");
        bill.setTotalAmount(agreement.getDepositMoney());
        bill.setRentAmount(BigDecimal.ZERO);
        bill.setDueDate(agreement.getStartDate()); // 起租日应付
        bill.setStatus(BillStatusEnum.WAIT_PAY); // 待支付

        try {
            this.save(bill);
        } catch (DuplicateKeyException e) {
            log.warn("押金账单已存在，跳过: agreementId={}", agreement.getId());
        }
    }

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
        bill.setBillType((byte) 1); // 月租
        bill.setBillMonth(billMonth);
        bill.setRentAmount(agreement.getRentMoney());
        bill.setTotalAmount(agreement.getRentMoney().multiply(BigDecimal.valueOf(payMonths)));
        bill.setDueDate(dueDate);
        bill.setStatus(BillStatusEnum.WAIT_PAY); // 待支付

        try {
            this.save(bill);
        } catch (DuplicateKeyException e) {
            log.warn("账单已存在，跳过: agreementId={}, month={}", agreement.getId(), billMonth);
        }
    }

    @Override
    public IPage<RentBillPageVO> queryBillPage(PageQuery pageQuery, Integer status) {
        Long userId = UserContext.getRequiredUserId();
        Page<RentBill> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        
        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RentBill::getTenantId, userId)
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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payBill(Long id, BillPayDTO dto) {
        RentBill bill = this.getById(id);
        if (bill == null) throw new BusinessException(ResultCode.BILL_NOT_FOUND);
        
        if (!bill.getTenantId().equals(UserContext.getRequiredUserId())) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }
        
        if (bill.getStatus() == BillStatusEnum.PAID) { // 已支付
            throw new BusinessException(ResultCode.BILL_ALREADY_PAID);
        }
        if (bill.getStatus() == BillStatusEnum.INVALID || bill.getStatus() == BillStatusEnum.OVERDUE) {
            throw new BusinessException(ResultCode.BILL_INVALID);
        }
        if (dto.getPayAmount() != null && bill.getTotalAmount() != null
                && dto.getPayAmount().compareTo(bill.getTotalAmount()) != 0) {
            throw new BusinessException(ResultCode.BILL_AMOUNT_ERROR);
        }
        
        // 1. 更新账单状态
        bill.setStatus(BillStatusEnum.PAID); // 已支付
        bill.setPayTime(LocalDateTime.now());
        bill.setPaidAmount(bill.getTotalAmount()); 
        this.updateById(bill);
        
        // 2. 生成支付记录
        PaymentRecord record = new PaymentRecord();
        record.setId(IdUtil.getSnowflakeNextId());
        record.setPayNo("P" + IdUtil.getSnowflakeNextIdStr());
        record.setBillId(bill.getId());
        record.setAgreementId(bill.getAgreementId());
        record.setPayerId(bill.getTenantId());
        record.setPayeeId(bill.getLandlordId());
        record.setPayAmount(bill.getTotalAmount());
        record.setPayType(dto.getPayType().byteValue());
        record.setStatus((byte) 1); // 成功
        record.setPayTime(LocalDateTime.now());
        record.setCreateTime(LocalDateTime.now());
        
        paymentRecordService.save(record);
    }
}
