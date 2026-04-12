package com.snowvictor.renthousebackend.modules.agreement.helper;

import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 付款方式辅助类
 *
 * <p>职责：解析和格式化付款方式（如 "y1f3" -> "押1付3"）
 *
 * @author MoYuan
 * @since 2026-04-04
 */
@Component
public class PayMethodHelper {

    private static final Pattern PAY_METHOD_PATTERN = Pattern.compile("^y(\\d+)f(\\d+)$", Pattern.CASE_INSENSITIVE);

    /**
     * 解析付款方式规则
     *
     * @param payMethod 付款方式字符串（如 "y1f3"）
     * @return 付款方式规则
     * @throws BusinessException 如果付款方式格式不正确
     */
    public PayMethodRule parsePayMethodRule(String payMethod) {
        if (StrUtil.isBlank(payMethod)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "付款方式不支持");
        }
        Matcher matcher = PAY_METHOD_PATTERN.matcher(payMethod.trim());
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

    /**
     * 格式化付款方式为中文
     *
     * @param payMethod 付款方式字符串（如 "y1f3"）
     * @return 中文格式（如 "押1付3"）
     */
    public static String formatPayMethod(String payMethod) {
        if (StrUtil.isBlank(payMethod)) {
            return "";
        }
        Matcher matcher = PAY_METHOD_PATTERN.matcher(payMethod.trim());
        if (!matcher.matches()) {
            return payMethod;
        }
        return "押" + matcher.group(1) + "付" + matcher.group(2);
    }

    /**
     * 付款方式规则
     */
    @Getter
    public static class PayMethodRule {
        private final int depositMonths;
        private final int payMonths;

        public PayMethodRule(int depositMonths, int payMonths) {
            this.depositMonths = depositMonths;
            this.payMonths = payMonths;
        }
    }
}
