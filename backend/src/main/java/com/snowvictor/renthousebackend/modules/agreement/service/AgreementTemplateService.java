package com.snowvictor.renthousebackend.modules.agreement.service;

import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;

/**
 * 合同模板服务
 * <p>
 * 封装合同模板的加载和渲染逻辑
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface AgreementTemplateService {

    /**
     * 渲染合同内容
     *
     * @param agreement 合同信息
     * @param house     房源信息
     * @param landlord  房东信息
     * @param tenant    租客信息
     * @return 渲染后的合同HTML内容
     */
    String renderContent(Agreement agreement, House house, SysUser landlord, SysUser tenant);

    /**
     * 加载合同模板
     *
     * @return 合同模板内容
     */
    String loadTemplate();

    /**
     * 刷新模板缓存
     * <p>
     * 用于模板更新后重新加载
     * </p>
     */
    void refreshTemplateCache();

    /**
     * 格式化付款方式显示
     *
     * @param payMethod 付款方式 (如 y1f3)
     * @return 格式化后的显示 (如 押1付3)
     */
    String formatPayMethod(String payMethod);

    /**
     * XSS 防护：过滤危险的 HTML 标签和属性
     *
     * @param html 原始 HTML
     * @return 安全的 HTML
     */
    String sanitizeHtml(String html);
}
