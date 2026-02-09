package com.snowvictor.renthousebackend.modules.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.bill.dto.BillPayDTO;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;

import java.time.LocalDate;

/**
 * <p>
 * 租金账单表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface RentBillService extends IService<RentBill> {

    /**
     * 生成押金账单
     * @param agreement 合同
     */
    void createDepositBill(Agreement agreement);

    /**
     * 生成租金账单
     * @param agreement 合同
     * @param dueDate 应付日期
     * @param billMonth 账单月份 (yyyy-MM)
     * @param payMonths 付几(月)
     */
    void createRentBill(Agreement agreement, LocalDate dueDate, String billMonth, int payMonths);

    /**
     * 分页查询账单
     * @param pageQuery 分页参数
     * @param status 状态
     * @return 分页结果
     */
    IPage<RentBillPageVO> queryBillPage(PageQuery pageQuery, Integer status);

    /**
     * 房东视角分页查询账单
     */
    IPage<RentBillPageVO> queryLandlordBillPage(PageQuery pageQuery, Integer status);

    /**
     * 管理端分页查询账单
     */
    com.baomidou.mybatisplus.core.metadata.IPage<com.snowvictor.renthousebackend.modules.bill.vo.AdminBillPageVO> adminPage(
            com.snowvictor.renthousebackend.modules.bill.dto.AdminBillPageQueryDTO dto);

    /**
     * 管理端账单详情
     */
    com.snowvictor.renthousebackend.modules.bill.vo.AdminBillPageVO adminDetail(Long id);

    /**
     * 管理端核销账单
     */
    void adminConfirmPaid(Long id);

    /**
     * 管理端作废账单
     */
    void adminVoidBill(Long id);

    /**
     * 支付账单 (模拟)
     * @param id 账单ID
     * @param dto 支付参数
     */
    void payBill(Long id, BillPayDTO dto);
}

