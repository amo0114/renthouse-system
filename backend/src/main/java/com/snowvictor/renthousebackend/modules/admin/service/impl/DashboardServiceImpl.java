package com.snowvictor.renthousebackend.modules.admin.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snowvictor.renthousebackend.common.constant.UserRoleConstants;
import com.snowvictor.renthousebackend.modules.admin.service.DashboardService;
import com.snowvictor.renthousebackend.modules.admin.vo.*;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.mapper.PaymentRecordMapper;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @Author: MoYuan
 * @Date: 2026/1/27
 * @Description: 管理端数据看板服务实现类
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {


    private final SysUserService userService;
    private final HouseService houseService;
    private final AgreementService agreementService;
    private final RentBillMapper rentBillMapper;
    private final PaymentRecordMapper paymentRecordMapper;

    /**
     * 获取后台首页整体统计概览数据
     */
    @Override
    public DashboardOverviewVO getStatistics() {
        // 查询总用户数,只查询正常状态的用户,并且角色为房东或租客
        long userCount = userService.count(Wrappers.<SysUser>lambdaQuery()
                .in(SysUser::getRole, UserRoleConstants.LANDLORD, UserRoleConstants.TENANT)
                .eq(SysUser::getStatus, 1));
        // 查询总房源数,查询除了审核中和已下架的
        long houseCount = houseService.count(Wrappers.<House>lambdaQuery()
                .in(House::getStatus, HouseStatusEnum.PUBLISHED, HouseStatusEnum.RENTED));
        // 查询有效合同数
        LocalDate today = LocalDate.now();
        long agreementCount = agreementService.count(Wrappers.<Agreement>lambdaQuery()
                .eq(Agreement::getStatus, AgreementStatusEnum.EFFECTIVE)
                // 当前日期在租期范围内
                .le(Agreement::getStartDate, today)
                .ge(Agreement::getEndDate, today));

        // 计算本月累计收入（已支付账单的 total_amount 之和）
        LocalDate firstDayOfMonth = today.withDayOfMonth(1);
        LocalDateTime monthStart = firstDayOfMonth.atStartOfDay();
        LocalDateTime monthEnd = today.atTime(23, 59, 59);

        BigDecimal monthlyIncome = calculateMonthlyIncome(monthStart, monthEnd);

        //查询房源状态分布
        Map<HouseStatusEnum, Long> houseStatusMap = houseService.list(Wrappers.<House>lambdaQuery()
                        .select(House::getStatus))
                .stream()
                .collect(Collectors.groupingBy(House::getStatus, Collectors.counting()));
        // 构建房源状态分布对象
        HouseStatusVO houseStatusVO = new HouseStatusVO();
        houseStatusVO.setPending(houseStatusMap.getOrDefault(HouseStatusEnum.AUDITING, 0L).intValue());
        houseStatusVO.setPublished(houseStatusMap.getOrDefault(HouseStatusEnum.PUBLISHED, 0L).intValue());
        houseStatusVO.setRented(houseStatusMap.getOrDefault(HouseStatusEnum.RENTED, 0L).intValue());
        houseStatusVO.setOffline(houseStatusMap.getOrDefault(HouseStatusEnum.OFF_SHELF, 0L).intValue());

        // 封装各类数据
        DashboardOverviewVO dashboardOverviewVO = new DashboardOverviewVO();
        dashboardOverviewVO.setTotalUsers(userCount);
        dashboardOverviewVO.setTotalHouses(houseCount);
        // 转换为分存储（前端除以100显示）
        dashboardOverviewVO.setMonthlyIncome(monthlyIncome.multiply(new BigDecimal("100")).longValue());
        dashboardOverviewVO.setActiveAgreements(agreementCount);
        dashboardOverviewVO.setHouseStatus(houseStatusVO);
        return dashboardOverviewVO;
    }

    /**
     * 计算本月累计收入
     * 统计本月已支付账单的实付金额
     */
    private BigDecimal calculateMonthlyIncome(LocalDateTime monthStart, LocalDateTime monthEnd) {
        // 查询本月已支付的账单
        List<RentBill> paidBills = rentBillMapper.selectList(
                Wrappers.<RentBill>lambdaQuery()
                        .select(RentBill::getPaidAmount, RentBill::getPayTime)
                        .eq(RentBill::getStatus, BillStatusEnum.PAID)
                        .ge(RentBill::getPayTime, monthStart)
                        .le(RentBill::getPayTime, monthEnd)
        );

        if (paidBills.isEmpty()) {
            return BigDecimal.ZERO;
        }

        return paidBills.stream()
                .map(RentBill::getPaidAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * 获取趋势数据（近7天或近30天）
     */
    @Override
    public DashboardTrendVO getRecentTrend(String type) {
        // 确定查询天数
        int days = "month".equals(type) ? 30 : 7;

        // 计算日期范围
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days - 1);

        // 生成日期列表
        List<String> dates = new ArrayList<>();
        LocalDate currentDate = startDate;
        while (!currentDate.isAfter(endDate)) {
            dates.add(currentDate.toString());
            currentDate = currentDate.plusDays(1);
        }

        // 查询用户新增数据（只统计房东和租客）
        List<SysUser> userList = userService.list(Wrappers.<SysUser>lambdaQuery()
                .select(SysUser::getCreateTime)
                .in(SysUser::getRole, UserRoleConstants.LANDLORD, UserRoleConstants.TENANT)
                .ge(SysUser::getCreateTime, startDate.atStartOfDay())
                .le(SysUser::getCreateTime, endDate.atTime(23, 59, 59)));

        // 查询房源新增数据
        List<House> houseList = houseService.list(Wrappers.<House>lambdaQuery()
                .select(House::getCreateTime)
                .ge(House::getCreateTime, startDate.atStartOfDay())
                .le(House::getCreateTime, endDate.atTime(23, 59, 59)));

        // 查询合同新增数据
        List<Agreement> agreementList = agreementService.list(Wrappers.<Agreement>lambdaQuery()
                .select(Agreement::getCreateTime)
                .ge(Agreement::getCreateTime, startDate.atStartOfDay())
                .le(Agreement::getCreateTime, endDate.atTime(23, 59, 59)));

        // 按日期分组统计用户
        Map<String, Long> userCountMap = userList.stream()
                .collect(Collectors.groupingBy(
                        user -> user.getCreateTime().toLocalDate().toString(),
                        Collectors.counting()
                ));

        // 按日期分组统计房源
        Map<String, Long> houseCountMap = houseList.stream()
                .collect(Collectors.groupingBy(
                        house -> house.getCreateTime().toLocalDate().toString(),
                        Collectors.counting()
                ));

        // 按日期分组统计合同
        Map<String, Long> agreementCountMap = agreementList.stream()
                .collect(Collectors.groupingBy(
                        agreement -> agreement.getCreateTime().toLocalDate().toString(),
                        Collectors.counting()
                ));

        // 构建每日数据列表（保证与dates顺序一致，没有数据的日期填0）
        List<Integer> users = new ArrayList<>();
        List<Integer> houses = new ArrayList<>();
        List<Integer> agreements = new ArrayList<>();

        for (String date : dates) {
            users.add(userCountMap.getOrDefault(date, 0L).intValue());
            houses.add(houseCountMap.getOrDefault(date, 0L).intValue());
            agreements.add(agreementCountMap.getOrDefault(date, 0L).intValue());
        }

        // 封装返回对象
        DashboardTrendVO trendVO = new DashboardTrendVO();
        trendVO.setDates(dates);
        trendVO.setUsers(users);
        trendVO.setHouses(houses);
        trendVO.setAgreements(agreements);

        return trendVO;
    }

    @Override
    public DashboardPendingHouseVO getPendingHouses() {
        return null;
    }

    @Override
    public DashboardRecentRepairVO getRecentRepairs() {
        return null;
    }
}