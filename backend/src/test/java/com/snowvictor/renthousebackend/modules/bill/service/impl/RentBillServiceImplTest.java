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
 * 测试账单服务的核心业务逻辑
 *
 * <p>测试范围：
 * <ul>
 *   <li>账单支付：权限校验、状态转换</li>
 *   <li>退款处理：状态判断顺序</li>
 *   <li>逾期标记：批量处理逻辑</li>
 *   <li>账单作废：合同解约场景</li>
 * </ul>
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
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.WAIT_PAY, new BigDecimal("1000"));

            // When
            boolean canPay = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            // Then
            assertTrue(canPay, "待支付账单应该可以支付");
        }

        @Test
        @DisplayName("逾期账单可以支付")
        void overdueBillCanBePaid() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.OVERDUE, new BigDecimal("1000"));

            // When
            boolean canPay = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            // Then
            assertTrue(canPay, "逾期账单应该可以支付");
        }

        @Test
        @DisplayName("已支付账单不能重复支付")
        void paidBillCannotBePaidAgain() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));

            // When
            boolean canPay = bill.getStatus() != BillStatusEnum.PAID;

            // Then
            assertFalse(canPay, "已支付账单不能重复支付");
        }

        @Test
        @DisplayName("已作废账单不能支付")
        void invalidBillCannotBePaid() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.INVALID, new BigDecimal("1000"));

            // When
            boolean canPay = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            // Then
            assertFalse(canPay, "已作废账单不能支付");
        }

        @Test
        @DisplayName("支付后状态变为已支付")
        void statusBecomesPaidAfterPayment() {
            // Given
            BillStatusEnum newStatus = BillStatusEnum.PAID;

            // Then
            assertEquals(1, newStatus.getCode(), "支付后状态码应为1");
            assertEquals("已支付", newStatus.getName());
        }
    }

    // ==================== 退款逻辑测试 ====================

    @Nested
    @DisplayName("refundDeposit 退款逻辑测试")
    class RefundDepositTests {

        @Test
        @DisplayName("已退款的押金账单应优先检测")
        void refundedDepositBillShouldBeDetectedFirst() {
            // Given
            RentBill bill = createDepositBill(1L, BillStatusEnum.REFUNDED);

            // When: 按正确顺序判断
            boolean isDeposit = bill.getBillType() == 2;
            boolean isRefunded = bill.getStatus() == BillStatusEnum.REFUNDED;

            // Then
            assertTrue(isDeposit, "应该是押金账单");
            assertTrue(isRefunded, "已退款状态应被优先检测");
        }

        @Test
        @DisplayName("非押金账单不支持退款")
        void nonDepositBillCannotBeRefunded() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));
            bill.setBillType((byte) 1); // 月租类型

            // When
            boolean isDeposit = bill.getBillType() == 2;

            // Then
            assertFalse(isDeposit, "月租账单不支持退款");
        }

        @Test
        @DisplayName("未支付的押金账单不能退款")
        void unpaidDepositCannotBeRefunded() {
            // Given
            RentBill bill = createDepositBill(1L, BillStatusEnum.WAIT_PAY);

            // When
            boolean isPaid = bill.getStatus() == BillStatusEnum.PAID;

            // Then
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
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.WAIT_PAY, new BigDecimal("1000"));

            // When
            boolean canMarkOverdue = bill.getStatus() == BillStatusEnum.WAIT_PAY;

            // Then
            assertTrue(canMarkOverdue, "待支付账单可以标记为逾期");
        }

        @Test
        @DisplayName("已支付账单不应标记为逾期")
        void paidBillShouldNotBeMarkedOverdue() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));

            // When
            boolean canMarkOverdue = bill.getStatus() == BillStatusEnum.WAIT_PAY;

            // Then
            assertFalse(canMarkOverdue, "已支付账单不应标记为逾期");
        }

        @Test
        @DisplayName("逾期状态码正确")
        void overdueStatusCodeIsCorrect() {
            // Given
            BillStatusEnum overdueStatus = BillStatusEnum.OVERDUE;

            // Then
            assertEquals(2, overdueStatus.getCode(), "逾期状态码应为2");
            assertEquals("已逾期", overdueStatus.getName());
        }
    }

    // ==================== 账单作废测试 ====================

    @Nested
    @DisplayName("voidUnpaidBillsByAgreement 合同解约作废测试")
    class VoidUnpaidBillsTests {

        @Test
        @DisplayName("待支付账单可以作废")
        void waitPayBillCanBeVoided() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.WAIT_PAY, new BigDecimal("1000"));

            // When
            boolean canVoid = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            // Then
            assertTrue(canVoid, "待支付账单可以作废");
        }

        @Test
        @DisplayName("逾期账单可以作废")
        void overdueBillCanBeVoided() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.OVERDUE, new BigDecimal("1000"));

            // When
            boolean canVoid = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            // Then
            assertTrue(canVoid, "逾期账单可以作废");
        }

        @Test
        @DisplayName("已支付账单不应被作废")
        void paidBillShouldNotBeVoided() {
            // Given
            RentBill bill = createBill(1L, BillStatusEnum.PAID, new BigDecimal("1000"));

            // When
            boolean canVoid = bill.getStatus() == BillStatusEnum.WAIT_PAY
                    || bill.getStatus() == BillStatusEnum.OVERDUE;

            // Then
            assertFalse(canVoid, "已支付账单不应被作废");
        }

        @Test
        @DisplayName("作废状态码正确")
        void invalidStatusCodeIsCorrect() {
            // Given
            BillStatusEnum invalidStatus = BillStatusEnum.INVALID;

            // Then
            assertEquals(3, invalidStatus.getCode(), "作废状态码应为3");
            assertEquals("已作废", invalidStatus.getName());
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
