package com.snowvictor.renthousebackend.modules.bill.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.mapper.PaymentRecordMapper;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.bill.service.IncomeService;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeMonthlyVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeOverviewVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeRecordVO;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeTrendVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 收入服务实现类
 */
@Service
public class IncomeServiceImpl implements IncomeService {

    private final PaymentRecordMapper paymentRecordMapper;
    private final RentBillMapper rentBillMapper;
    private final HouseService houseService;
    private final SysUserService sysUserService;

    public IncomeServiceImpl(PaymentRecordMapper paymentRecordMapper,
                             RentBillMapper rentBillMapper,
                             HouseService houseService,
                             SysUserService sysUserService) {
        this.paymentRecordMapper = paymentRecordMapper;
        this.rentBillMapper = rentBillMapper;
        this.houseService = houseService;
        this.sysUserService = sysUserService;
    }

    @Override
    public IncomeOverviewVO getLandlordOverview(Long landlordId) {
        IncomeOverviewVO vo = new IncomeOverviewVO();

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        YearMonth currentMonth = YearMonth.now();

        // 查询已支付的支付记录（房东作为收款人）
        LambdaQueryWrapper<PaymentRecord> paidWrapper = new LambdaQueryWrapper<>();
        paidWrapper.eq(PaymentRecord::getPayeeId, landlordId)
                   .eq(PaymentRecord::getStatus, (byte) 1); // 已支付

        List<PaymentRecord> allPaidRecords = paymentRecordMapper.selectList(paidWrapper);

        // 累计总收入
        BigDecimal totalIncome = allPaidRecords.stream()
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalIncome(totalIncome);

        // 本月收入和订单数
        LocalDateTime monthStart = currentMonth.atDay(1).atStartOfDay();
        LocalDateTime monthEnd = currentMonth.atEndOfMonth().atTime(23, 59, 59);

        List<PaymentRecord> monthRecords = allPaidRecords.stream()
                .filter(r -> r.getPayTime() != null
                        && r.getPayTime().isAfter(monthStart)
                        && r.getPayTime().isBefore(monthEnd))
                .toList();

        BigDecimal monthIncome = monthRecords.stream()
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setMonthIncome(monthIncome);
        vo.setMonthOrderCount(monthRecords.size());

        // 待收款金额（待支付的账单）
        LambdaQueryWrapper<RentBill> pendingBillWrapper = new LambdaQueryWrapper<>();
        pendingBillWrapper.eq(RentBill::getLandlordId, landlordId)
                          .eq(RentBill::getStatus, BillStatusEnum.WAIT_PAY);

        List<RentBill> pendingBills = rentBillMapper.selectList(pendingBillWrapper);
        BigDecimal pendingAmount = pendingBills.stream()
                .map(bill -> bill.getTotalAmount().subtract(
                        bill.getPaidAmount() != null ? bill.getPaidAmount() : BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setPendingAmount(pendingAmount);
        vo.setPendingCount(pendingBills.size());

        // 昨日收入
        LocalDateTime yesterdayStart = yesterday.atStartOfDay();
        LocalDateTime yesterdayEnd = yesterday.atTime(23, 59, 59);

        BigDecimal yesterdayIncome = allPaidRecords.stream()
                .filter(r -> r.getPayTime() != null
                        && r.getPayTime().isAfter(yesterdayStart)
                        && r.getPayTime().isBefore(yesterdayEnd))
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setYesterdayIncome(yesterdayIncome);

        // 今日收入
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.atTime(23, 59, 59);

        BigDecimal todayIncome = allPaidRecords.stream()
                .filter(r -> r.getPayTime() != null
                        && r.getPayTime().isAfter(todayStart)
                        && r.getPayTime().isBefore(todayEnd))
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTodayIncome(todayIncome);

        return vo;
    }

    @Override
    public IPage<IncomeRecordVO> getLandlordRecords(Long landlordId, Integer pageNo, Integer pageSize) {
        Page<PaymentRecord> page = new Page<>(pageNo, pageSize);

        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getPayeeId, landlordId)
               .eq(PaymentRecord::getStatus, (byte) 1) // 已支付
               .orderByDesc(PaymentRecord::getPayTime);

        Page<PaymentRecord> recordPage = paymentRecordMapper.selectPage(page, wrapper);
        List<PaymentRecord> records = recordPage.getRecords();

        if (records.isEmpty()) {
            return recordPage.convert(r -> new IncomeRecordVO());
        }

        // 批量查询关联数据
        List<Long> billIds = records.stream().map(PaymentRecord::getBillId).distinct().toList();
        List<Long> payerIds = records.stream().map(PaymentRecord::getPayerId).distinct().toList();

        Map<Long, RentBill> billMap = rentBillMapper.selectByIds(billIds)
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
            IncomeRecordVO vo = new IncomeRecordVO();
            vo.setId(record.getId());
            vo.setPayNo(record.getPayNo());
            vo.setBillId(record.getBillId());
            vo.setPayerId(record.getPayerId());
            vo.setPayAmount(record.getPayAmount());
            vo.setPayType(record.getPayType());
            vo.setPayTypeName(getPayTypeName(record.getPayType()));
            vo.setPayTime(record.getPayTime());

            RentBill bill = billMap.get(record.getBillId());
            if (bill != null) {
                vo.setBillNo(bill.getBillNo());
                vo.setHouseId(bill.getHouseId());
                vo.setHouseTitle(houseMap.getOrDefault(bill.getHouseId(), "未知房源"));
                vo.setBillMonth(bill.getBillMonth());
                vo.setTenantId(bill.getTenantId());
            }

            SysUser payer = payerMap.get(record.getPayerId());
            if (payer != null) {
                String name = payer.getRealName() != null ? payer.getRealName() : payer.getNickname();
                vo.setPayerName(name);
                vo.setPayerAvatar(payer.getAvatar());
                // 如果账单中的租客ID等于付款人ID，则设置租客姓名
                if (bill != null && bill.getTenantId() != null && bill.getTenantId().equals(record.getPayerId())) {
                    vo.setTenantName(name);
                }
            }

            return vo;
        });
    }

    @Override
    public List<IncomeMonthlyVO> getLandlordMonthlyStats(Long landlordId, Integer year) {
        if (year == null) {
            year = LocalDate.now().getYear();
        }

        List<IncomeMonthlyVO> result = new ArrayList<>();

        // 查询该房东所有已支付的支付记录
        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getPayeeId, landlordId)
               .eq(PaymentRecord::getStatus, (byte) 1);

        List<PaymentRecord> records = paymentRecordMapper.selectList(wrapper);

        // 获取所有账单信息，用于判断账单类型
        List<Long> billIds = records.stream().map(PaymentRecord::getBillId).distinct().toList();
        Map<Long, RentBill> billMap = billIds.isEmpty()
                ? new HashMap<>()
                : rentBillMapper.selectByIds(billIds).stream()
                    .collect(Collectors.toMap(RentBill::getId, b -> b));

        // 按月份分组统计
        YearMonth startMonth = YearMonth.of(year, 1);
        YearMonth endMonth = YearMonth.of(year, 12);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM");

        for (int month = 1; month <= 12; month++) {
            YearMonth yearMonth = YearMonth.of(year, month);
            IncomeMonthlyVO vo = new IncomeMonthlyVO();
            vo.setMonth(yearMonth.format(formatter));

            final int targetMonth = month;
            final int targetYear = year;

            List<PaymentRecord> monthRecords = records.stream()
                    .filter(r -> r.getPayTime() != null
                            && r.getPayTime().getYear() == targetYear
                            && r.getPayTime().getMonthValue() == targetMonth)
                    .toList();

            vo.setIncome(monthRecords.stream()
                    .map(PaymentRecord::getPayAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            vo.setOrderCount(monthRecords.size());

            // 按账单类型分类统计
            BigDecimal rentIncome = BigDecimal.ZERO;
            BigDecimal depositIncome = BigDecimal.ZERO;
            BigDecimal otherIncome = BigDecimal.ZERO;

            for (PaymentRecord record : monthRecords) {
                RentBill bill = billMap.get(record.getBillId());
                if (bill != null) {
                    Byte billType = bill.getBillType();
                    BigDecimal amount = record.getPayAmount() != null ? record.getPayAmount() : BigDecimal.ZERO;

                    if (billType != null) {
                        if (billType == 1) { // 月租
                            rentIncome = rentIncome.add(amount);
                        } else if (billType == 2) { // 押金
                            depositIncome = depositIncome.add(amount);
                        } else { // 其他
                            otherIncome = otherIncome.add(amount);
                        }
                    } else {
                        otherIncome = otherIncome.add(amount);
                    }
                }
            }

            vo.setRentIncome(rentIncome);
            vo.setDepositIncome(depositIncome);
            vo.setOtherIncome(otherIncome);

            result.add(vo);
        }

        return result;
    }

    @Override
    public IncomeTrendVO getLandlordTrend(Long landlordId, Integer days) {
        if (days == null || (days != 7 && days != 30)) {
            days = 7;
        }

        IncomeTrendVO vo = new IncomeTrendVO();
        List<String> dates = new ArrayList<>();
        List<BigDecimal> amounts = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();

        // 查询该房东所有已支付的支付记录
        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getPayeeId, landlordId)
               .eq(PaymentRecord::getStatus, (byte) 1);

        List<PaymentRecord> records = paymentRecordMapper.selectList(wrapper);

        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");

        for (int i = days - 1; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            dates.add(date.format(formatter));

            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.atTime(23, 59, 59);

            List<PaymentRecord> dayRecords = records.stream()
                    .filter(r -> r.getPayTime() != null
                            && r.getPayTime().isAfter(dayStart)
                            && r.getPayTime().isBefore(dayEnd))
                    .toList();

            amounts.add(dayRecords.stream()
                    .map(PaymentRecord::getPayAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            counts.add(dayRecords.size());
        }

        vo.setDates(dates);
        vo.setAmounts(amounts);
        vo.setCounts(counts);

        return vo;
    }

    @Override
    public IncomeOverviewVO getPlatformOverview() {
        IncomeOverviewVO vo = new IncomeOverviewVO();

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        YearMonth currentMonth = YearMonth.now();

        // 查询所有已支付的支付记录
        LambdaQueryWrapper<PaymentRecord> paidWrapper = new LambdaQueryWrapper<>();
        paidWrapper.eq(PaymentRecord::getStatus, (byte) 1); // 已支付

        List<PaymentRecord> allPaidRecords = paymentRecordMapper.selectList(paidWrapper);

        // 累计总收入
        BigDecimal totalIncome = allPaidRecords.stream()
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalIncome(totalIncome);

        // 本月收入和订单数
        LocalDateTime monthStart = currentMonth.atDay(1).atStartOfDay();
        LocalDateTime monthEnd = currentMonth.atEndOfMonth().atTime(23, 59, 59);

        List<PaymentRecord> monthRecords = allPaidRecords.stream()
                .filter(r -> r.getPayTime() != null
                        && r.getPayTime().isAfter(monthStart)
                        && r.getPayTime().isBefore(monthEnd))
                .toList();

        BigDecimal monthIncome = monthRecords.stream()
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setMonthIncome(monthIncome);
        vo.setMonthOrderCount(monthRecords.size());

        // 待收款金额（待支付的账单）
        LambdaQueryWrapper<RentBill> pendingBillWrapper = new LambdaQueryWrapper<>();
        pendingBillWrapper.eq(RentBill::getStatus, BillStatusEnum.WAIT_PAY);

        List<RentBill> pendingBills = rentBillMapper.selectList(pendingBillWrapper);
        BigDecimal pendingAmount = pendingBills.stream()
                .map(bill -> bill.getTotalAmount().subtract(
                        bill.getPaidAmount() != null ? bill.getPaidAmount() : BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setPendingAmount(pendingAmount);
        vo.setPendingCount(pendingBills.size());

        // 昨日收入
        LocalDateTime yesterdayStart = yesterday.atStartOfDay();
        LocalDateTime yesterdayEnd = yesterday.atTime(23, 59, 59);

        BigDecimal yesterdayIncome = allPaidRecords.stream()
                .filter(r -> r.getPayTime() != null
                        && r.getPayTime().isAfter(yesterdayStart)
                        && r.getPayTime().isBefore(yesterdayEnd))
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setYesterdayIncome(yesterdayIncome);

        // 今日收入
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.atTime(23, 59, 59);

        BigDecimal todayIncome = allPaidRecords.stream()
                .filter(r -> r.getPayTime() != null
                        && r.getPayTime().isAfter(todayStart)
                        && r.getPayTime().isBefore(todayEnd))
                .map(PaymentRecord::getPayAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTodayIncome(todayIncome);

        return vo;
    }

    @Override
    public IncomeTrendVO getPlatformTrend(Integer days) {
        if (days == null || (days != 7 && days != 30)) {
            days = 7;
        }

        IncomeTrendVO vo = new IncomeTrendVO();
        List<String> dates = new ArrayList<>();
        List<BigDecimal> amounts = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();

        // 查询所有已支付的支付记录
        LambdaQueryWrapper<PaymentRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PaymentRecord::getStatus, (byte) 1);

        List<PaymentRecord> records = paymentRecordMapper.selectList(wrapper);

        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");

        for (int i = days - 1; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            dates.add(date.format(formatter));

            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.atTime(23, 59, 59);

            List<PaymentRecord> dayRecords = records.stream()
                    .filter(r -> r.getPayTime() != null
                            && r.getPayTime().isAfter(dayStart)
                            && r.getPayTime().isBefore(dayEnd))
                    .toList();

            amounts.add(dayRecords.stream()
                    .map(PaymentRecord::getPayAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            counts.add(dayRecords.size());
        }

        vo.setDates(dates);
        vo.setAmounts(amounts);
        vo.setCounts(counts);

        return vo;
    }

    /**
     * 获取支付类型名称
     */
    private String getPayTypeName(Byte payType) {
        if (payType == null) {
            return "未知";
        }
        return switch (payType) {
            case 1 -> "支付宝";
            case 2 -> "微信";
            case 3 -> "银行卡";
            case 4 -> "现金";
            default -> "其他";
        };
    }
}
