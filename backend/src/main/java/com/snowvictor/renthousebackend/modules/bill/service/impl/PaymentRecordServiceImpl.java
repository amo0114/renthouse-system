package com.snowvictor.renthousebackend.modules.bill.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.mapper.PaymentRecordMapper;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.bill.service.PaymentRecordService;
import com.snowvictor.renthousebackend.modules.bill.vo.PaymentRecordPageVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 支付记录表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
public class PaymentRecordServiceImpl extends ServiceImpl<PaymentRecordMapper, PaymentRecord> implements PaymentRecordService {

    private final RentBillMapper rentBillMapper;
    private final HouseService houseService;
    private final SysUserService sysUserService;

    public PaymentRecordServiceImpl(RentBillMapper rentBillMapper,
                                    HouseService houseService,
                                    SysUserService sysUserService) {
        this.rentBillMapper = rentBillMapper;
        this.houseService = houseService;
        this.sysUserService = sysUserService;
    }

    @Override
    public IPage<PaymentRecordPageVO> queryLandlordPage(PageQuery pageQuery, Integer status) {
        Long userId = UserContext.getRequiredUserId();

        Page<PaymentRecord> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getPayeeId, userId)
               .eq(status != null, PaymentRecord::getStatus, status)
               .orderByDesc(PaymentRecord::getPayTime)
               .orderByDesc(PaymentRecord::getCreateTime);

        Page<PaymentRecord> recordPage = this.page(page, wrapper);
        List<PaymentRecord> records = recordPage.getRecords();
        if (records.isEmpty()) {
            return recordPage.convert(r -> new PaymentRecordPageVO());
        }

        List<Long> billIds = records.stream().map(PaymentRecord::getBillId).distinct().toList();
        List<Long> payerIds = records.stream().map(PaymentRecord::getPayerId).distinct().toList();

        Map<Long, RentBill> billMap = rentBillMapper.selectBatchIds(billIds)
                .stream()
                .collect(Collectors.toMap(RentBill::getId, b -> b));

        List<Long> houseIds = billMap.values().stream()
                .map(RentBill::getHouseId)
                .distinct()
                .toList();
        Map<Long, String> houseMap = houseIds.isEmpty()
                ? new HashMap<>()
                : houseService.listByIds(houseIds).stream()
                    .collect(Collectors.toMap(House::getId, House::getTitle));

        Map<Long, SysUser> payerMap = payerIds.isEmpty()
                ? new HashMap<>()
                : sysUserService.listByIds(payerIds).stream()
                    .collect(Collectors.toMap(SysUser::getId, u -> u));

        return recordPage.convert(record -> {
            PaymentRecordPageVO vo = new PaymentRecordPageVO();
            vo.setId(record.getId());
            vo.setPayNo(record.getPayNo());
            vo.setBillId(record.getBillId());
            vo.setPayerId(record.getPayerId());
            vo.setPayAmount(record.getPayAmount());
            vo.setPayType(record.getPayType());
            vo.setStatus(record.getStatus());
            vo.setPayTime(record.getPayTime());

            RentBill bill = billMap.get(record.getBillId());
            if (bill != null) {
                vo.setBillNo(bill.getBillNo());
                vo.setHouseId(bill.getHouseId());
                vo.setHouseTitle(houseMap.getOrDefault(bill.getHouseId(), "未知房源"));
            }

            SysUser payer = payerMap.get(record.getPayerId());
            if (payer != null) {
                String name = payer.getRealName() != null ? payer.getRealName() : payer.getNickname();
                vo.setPayerName(name);
                vo.setPayerAvatar(payer.getAvatar());
            }

            return vo;
        });
    }
}
