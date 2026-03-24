package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.mapper.AgreementMapper;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementQueryService;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;

/**
 * 合同查询服务实现类
 * 职责：所有合同相关的查询操作
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgreementQueryServiceImpl implements AgreementQueryService {

    private final AgreementMapper agreementMapper;
    private final HouseService houseService;
    private final SysUserService sysUserService;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static volatile String agreementTemplate;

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

        Page<Agreement> result = agreementMapper.selectPage(page, wrapper);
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

        Page<Agreement> result = agreementMapper.selectPage(page, wrapper);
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
        Page<Agreement> result = agreementMapper.selectPage(page, wrapper);
        return convertToVOPage(result);
    }

    private IPage<AgreementPageVO> convertToVOPage(Page<Agreement> page) {
        if (page.getRecords().isEmpty()) {
            return new Page<>();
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
        Agreement agreement = agreementMapper.selectById(id);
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
        if (statusEnum != null) {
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
            vo.setContent(sanitizeHtml(vo.getContent()));
        }

        return vo;
    }

    @Override
    public byte[] exportAgreement(Long id) {
        Agreement agreement = agreementMapper.selectById(id);
        if (agreement == null) {
            throw new BusinessException(ResultCode.AGREEMENT_NOT_FOUND);
        }

        House house = houseService.getById(agreement.getHouseId());
        SysUser landlord = sysUserService.getById(agreement.getLandlordId());
        SysUser tenant = sysUserService.getById(agreement.getTenantId());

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

    // ==================== 私有辅助方法 ====================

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
        synchronized (AgreementQueryServiceImpl.class) {
            if (agreementTemplate != null) {
                return agreementTemplate;
            }
            try (InputStream input = AgreementQueryServiceImpl.class.getClassLoader()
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

    private String formatDateTime(java.time.LocalDateTime time) {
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

    private String sanitizeHtml(String html) {
        if (StrUtil.isBlank(html)) {
            return html;
        }
        String result = ReUtil.delAll("<script[^>]*>.*?</script>", html);
        result = ReUtil.delAll("<style[^>]*>.*?</style>", result);
        result = ReUtil.delAll("<iframe[^>]*>.*?</iframe>", result);
        result = ReUtil.delAll("<object[^>]*>.*?</object>", result);
        result = ReUtil.delAll("<embed[^>]*>", result);
        result = result.replaceAll("(?i)\\s+on\\w+\\s*=\\s*[\"'][^\"']*[\"']", "");
        result = result.replaceAll("(?i)\\s+on\\w+\\s*=\\s*[^\\s>]+", "");
        result = result.replaceAll("(?i)javascript\\s*:", "");
        result = result.replaceAll("(?i)data\\s*:", "");
        return result;
    }
}
