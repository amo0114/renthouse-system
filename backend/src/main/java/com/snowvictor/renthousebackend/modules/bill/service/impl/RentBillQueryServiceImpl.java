package com.snowvictor.renthousebackend.modules.bill.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.bill.dto.AdminBillPageQueryDTO;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.mapper.RentBillMapper;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillQueryService;
import com.snowvictor.renthousebackend.modules.bill.vo.AdminBillPageVO;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 账单查询服务实现类
 *
 * <p>遵循 CQRS 模式，仅处理账单查询操作
 *
 * @author MoYuan
 * @since 2026-04-04
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RentBillQueryServiceImpl implements RentBillQueryService {

    private final RentBillMapper rentBillMapper;
    private final HouseService houseService;
    private final SysUserService sysUserService;

    @Override
    public IPage<RentBillPageVO> queryBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId) {
        Long userId = UserContext.getRequiredUserId();
        Page<RentBill> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());

        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RentBill::getTenantId, userId)
               .eq(agreementId != null, RentBill::getAgreementId, agreementId)
               .eq(agreementId == null && houseId != null, RentBill::getHouseId, houseId)
               .eq(status != null, RentBill::getStatus, status)
               .orderByDesc(RentBill::getCreateTime);

        Page<RentBill> billPage = rentBillMapper.selectPage(page, wrapper);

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
    public IPage<RentBillPageVO> queryLandlordBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId) {
        Long userId = UserContext.getRequiredUserId();

        Page<RentBill> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RentBill::getLandlordId, userId)
               .eq(agreementId != null, RentBill::getAgreementId, agreementId)
               .eq(agreementId == null && houseId != null, RentBill::getHouseId, houseId)
               .eq(status != null, RentBill::getStatus, status)
               .orderByDesc(RentBill::getCreateTime);

        Page<RentBill> billPage = rentBillMapper.selectPage(page, wrapper);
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
    public IPage<AdminBillPageVO> adminPage(AdminBillPageQueryDTO dto) {
        Page<RentBill> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        LambdaQueryWrapper<RentBill> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(dto.getBillNo() != null && !dto.getBillNo().isBlank(), RentBill::getBillNo, dto.getBillNo())
               .eq(dto.getBillMonth() != null && !dto.getBillMonth().isBlank(), RentBill::getBillMonth, dto.getBillMonth())
               .eq(dto.getStatus() != null, RentBill::getStatus, dto.getStatus())
               .eq(dto.getBillType() != null, RentBill::getBillType, dto.getBillType())
               .orderByDesc(RentBill::getCreateTime);

        Page<RentBill> billPage = rentBillMapper.selectPage(page, wrapper);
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
        RentBill bill = rentBillMapper.selectById(id);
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
}
