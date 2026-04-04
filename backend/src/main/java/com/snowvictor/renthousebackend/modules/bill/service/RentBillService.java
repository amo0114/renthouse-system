package com.snowvictor.renthousebackend.modules.bill.service;

import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.bill.context.DepositBillContext;
import com.snowvictor.renthousebackend.modules.bill.context.RentBillContext;
import com.snowvictor.renthousebackend.modules.bill.dto.DepositRefundDTO;
import com.snowvictor.renthousebackend.modules.bill.dto.BillPayDTO;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.baomidou.mybatisplus.extension.service.IService;

import java.time.LocalDate;

/**
 * 租金账单命令服务接口
 *
 * <p>遵循 CQRS 模式，仅包含命令操作：
 * <ul>
 *   <li>创建账单（押金、租金、维修）</li>
 *   <li>支付账单</li>
 *   <li>退款操作</li>
 *   <li>逾期标记</li>
 *   <li>作废账单</li>
 * </ul>
 *
 * <p>查询操作请使用 {@link RentBillQueryService}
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
     * 生成押金账单（基于上下文，避免回查数据库）
     * @param context 押金账单创建上下文
     */
    void createDepositBill(DepositBillContext context);

    /**
     * 生成租金账单
     * @param agreement 合同
     * @param dueDate 应付日期
     * @param billMonth 账单月份 (yyyy-MM)
     * @param payMonths 付几(月)
     */
    void createRentBill(Agreement agreement, LocalDate dueDate, String billMonth, int payMonths);

    /**
     * 生成租金账单（基于上下文，避免回查数据库）
     * @param context 租金账单创建上下文
     * @param billMonth 账单月份 (yyyy-MM)
     * @param payMonths 付几(月)
     */
    void createRentBill(RentBillContext context, String billMonth, int payMonths);

    /**
     * 生成维修费用账单
     * @param repairOrder 报修工单
     */
    void createRepairBill(com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder repairOrder,
                          java.math.BigDecimal tenantAmount);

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

    /**
     * 作废合同下的未支付账单
     * <p>当合同解约或终止时调用，将未支付的租金账单（非押金）标记为已作废</p>
     * @param agreementId 合同ID
     */
    void voidUnpaidBillsByAgreement(Long agreementId);
}
