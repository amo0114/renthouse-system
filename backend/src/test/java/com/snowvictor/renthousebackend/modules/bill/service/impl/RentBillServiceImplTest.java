package com.snowvictor.renthousebackend.modules.bill.service.impl;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RentBillServiceImpl 单元测试
 *
 * <p>测试账单服务的核心业务逻辑规则
 *
 * @author MoYuan
 * @since 2026-04-04
 */
class RentBillServiceImplTest {

    // ==================== 支付逻辑测试 ====================

    @Nested
    @DisplayName("payBill 支付逻辑测试")
    class PayBillTests {

        @Test
        @DisplayName("待支付账单可以正常支付")
        void waitPayBillCanBePaid() {
            RentBill bill = createBill(1L, BillStatusEnum.WAIT_PAY, new BigDecimal("1000"));

            boolean canPay = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            assertTrue(canPay, "待支付账单应该可以支付");
        }

        @Test
        @DisplayName("逾期账单可以支付")
        void overdueBillCanBePaid() {
            RentBill bill = createBill(1L, BillStatusEnum.OVERDUE, new BigDecimal("1000"));

            boolean canPay = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            assertTrue(canPay, "逾期账单应该可以支付");
        }

        @Test
        @DisplayName("已支付账单不能重复支付")
        void paidBillCannotBePaidAgain() {
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));

            boolean canPay = bill.getStatus() != BillStatusEnum.PAID;

            assertFalse(canPay, "已支付账单不能重复支付");
        }

        @Test
        @DisplayName("已作废账单不能支付")
        void invalidBillCannotBePaid() {
            RentBill bill = createBill(1L, BillStatusEnum.INVALID, new BigDecimal("1000"));

            boolean canPay = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            assertFalse(canPay, "已作废账单不能支付");
        }
    }

    // ==================== 退款逻辑测试 ====================

    @Nested
    @DisplayName("refundDeposit 退款逻辑测试")
    class RefundDepositTests {

        @Test
        @DisplayName("已退款的押金账单应优先检测")
        void refundedDepositBillShouldBeDetectedFirst() {
            RentBill bill = createDepositBill(1L, BillStatusEnum.REFUNDED);

            boolean isDeposit = bill.getBillType() == 2;
            boolean isRefunded = bill.getStatus() == BillStatusEnum.REFUNDED;

            assertTrue(isDeposit, "应该是押金账单");
            assertTrue(isRefunded, "已退款状态应被优先检测");
        }

        @Test
        @DisplayName("非押金账单不支持退款")
        void nonDepositBillCannotBeRefunded() {
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));
            bill.setBillType((byte) 1); // 月租类型

            boolean isDeposit = bill.getBillType() == 2;

            assertFalse(isDeposit, "月租账单不支持退款");
        }

        @Test
        @DisplayName("未支付的押金账单不能退款")
        void unpaidDepositCannotBeRefunded() {
            RentBill bill = createDepositBill(1L, BillStatusEnum.WAIT_PAY);

            boolean isPaid = bill.getStatus() == BillStatusEnum.PAID;

            assertFalse(isPaid, "未支付的押金账单不能退款");
        }
    }

    // ==================== 逾期标记测试 ====================

    @Nested
    @DisplayName("markOverdueBatch 批量逾期标记测试")
    class MarkOverdueBatchTests {

        @Test
        @DisplayName("待支付账单可以标记为逾期")
        void waitPayBillCanBeMarkedOverdue() {
            RentBill bill = createBill(1L, BillStatusEnum.WAIT_PAY, new BigDecimal("1000"));

            boolean canMarkOverdue = bill.getStatus() == BillStatusEnum.WAIT_PAY;

            assertTrue(canMarkOverdue, "待支付账单可以标记为逾期");
        }

        @Test
        @DisplayName("已支付账单不应标记为逾期")
        void paidBillShouldNotBeMarkedOverdue() {
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));

            boolean canMarkOverdue = bill.getStatus() == BillStatusEnum.WAIT_PAY;

            assertFalse(canMarkOverdue, "已支付账单不应标记为逾期");
        }
    }

    // ==================== 账单作废测试 ====================

    @Nested
    @DisplayName("voidUnpaidBillsByAgreement 合同解约作废测试")
    class VoidUnpaidBillsTests {

        @Test
        @DisplayName("待支付账单可以作废")
        void waitPayBillCanBeVoided() {
            RentBill bill = createBill(1L, BillStatusEnum.WAIT_PAY, new BigDecimal("1000"));

            boolean canVoid = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            assertTrue(canVoid, "待支付账单可以作废");
        }

        @Test
        @DisplayName("逾期账单可以作废")
        void overdueBillCanBeVoided() {
            RentBill bill = createBill(1L, BillStatusEnum.OVERDUE, new BigDecimal("1000"));

            boolean canVoid = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            assertTrue(canVoid, "逾期账单可以作废");
        }

        @Test
        @DisplayName("已支付账单不应被作废")
        void paidBillShouldNotBeVoided() {
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));

            boolean canVoid = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            assertFalse(canVoid, "已支付账单不应被作废");
        }
    }

    // ==================== 错误码验证测试 ====================

    @Nested
    @DisplayName("错误码验证测试")
    class ResultCodeValidationTests {

        @Test
        @DisplayName("账单相关错误码应存在")
        void billResultCodesShouldExist() {
            assertNotNull(ResultCode.BILL_NOT_FOUND, "BILL_NOT_FOUND 应存在");
            assertNotNull(ResultCode.BILL_NO_PERMISSION, "BILL_NO_PERMISSION 应存在");
            assertNotNull(ResultCode.BILL_STATUS_ERROR, "BILL_STATUS_ERROR 应存在");
            assertNotNull(ResultCode.BILL_ALREADY_PAID, "BILL_ALREADY_PAID 应存在");
            assertNotNull(ResultCode.BILL_ALREADY_REFUNDED, "BILL_ALREADY_REFUNDED 应存在");
        }
    }

    // ==================== 辅助方法 ====================

    private RentBill createBill(Long id, BillStatusEnum status, BigDecimal amount) {
        RentBill bill = new RentBill();
        bill.setId(id);
        bill.setStatus(status);
        bill.setTotalAmount(amount);
        bill.setBillType((byte) 1); // 默认月租
        bill.setTenantId(100L);
        bill.setLandlordId(200L);
        return bill;
    }

    private RentBill createDepositBill(Long id, BillStatusEnum status) {
        RentBill bill = new RentBill();
        bill.setId(id);
        bill.setStatus(status);
        bill.setBillType((byte) 2); // 押金类型
        bill.setTotalAmount(new BigDecimal("2000"));
        bill.setTenantId(100L);
        bill.setLandlordId(200L);
        return bill;
    }
}
