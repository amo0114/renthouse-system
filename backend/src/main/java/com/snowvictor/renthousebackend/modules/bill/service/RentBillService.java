package com.snowvictor.renthousebackend.modules.bill.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.bill.dto.DepositRefundDTO;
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
     * 生成维修费用账单
     * @param repairOrder 报修工单
     */
    void createRepairBill(com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder repairOrder,
                          java.math.BigDecimal tenantAmount);

    /**
     * 分页查询账单
     * @param pageQuery 分页参数
     * @param status 状态
     * @return 分页结果
     */
    IPage<RentBillPageVO> queryBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId);

    /**
     * 分页查询账单（显式指定租客ID，供 AI Tool 等非标准上下文调用）
     * @param tenantId 租客ID
     * @param pageQuery 分页参数
     * @param status 账单状态
     * @param agreementId 合同ID（可选）
     * @param houseId 房源ID（可选）
     * @return 分页结果
     */
    IPage<RentBillPageVO> queryBillPageByUserId(Long tenantId, PageQuery pageQuery, Integer status, Long agreementId, Long houseId);

    /**
     * 房东视角分页查询账单
     */
    IPage<RentBillPageVO> queryLandlordBillPage(PageQuery pageQuery, Integer status, Long agreementId, Long houseId);

    /**
     * 房东视角分页查询账单（显式指定房东ID，供 AI Tool 等非标准上下文调用）
     * @param landlordId 房东ID
     * @param pageQuery 分页参数
     * @param status 账单状态
     * @param agreementId 合同ID（可选）
     * @param houseId 房源ID（可选）
     * @return 分页结果
     */
    IPage<RentBillPageVO> queryLandlordBillPageByUserId(Long landlordId, PageQuery pageQuery, Integer status, Long agreementId, Long houseId);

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

    /**
     * 批量标记逾期账单（兜底任务使用）
     * @param batchSize 每批处理数量
     * @return 实际处理的数量
     */
    int markOverdueBatch(int batchSize);

    /**
     * 押金退款
     * @param billId 押金账单ID
     * @param dto 退款参数
     */
    void refundDeposit(Long billId, DepositRefundDTO dto);
}

