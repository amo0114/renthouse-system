package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementTemplateService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同模板服务实现
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
public class AgreementTemplateServiceImpl implements AgreementTemplateService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 模板缓存（volatile 保证可见性）
     */
    private static volatile String agreementTemplate;

    @Override
    public String renderContent(Agreement agreement, House house, SysUser landlord, SysUser tenant) {
        String template = loadTemplate();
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

    @Override
    public String loadTemplate() {
        if (agreementTemplate != null) {
            return agreementTemplate;
        }
        synchronized (AgreementTemplateServiceImpl.class) {
            if (agreementTemplate != null) {
                return agreementTemplate;
            }
            try (InputStream input = AgreementTemplateServiceImpl.class.getClassLoader()
                    .getResourceAsStream("templates/agreement_template.html")) {
                if (input == null) {
                    agreementTemplate = "";
                    log.warn("合同模板文件不存在: templates/agreement_template.html");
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

    @Override
    public void refreshTemplateCache() {
        synchronized (AgreementTemplateServiceImpl.class) {
            agreementTemplate = null;
            loadTemplate();
            log.info("合同模板缓存已刷新");
        }
    }

    @Override
    public String formatPayMethod(String payMethod) {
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
    public String sanitizeHtml(String html) {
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

    // ==================== 私有辅助方法 ====================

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
}
