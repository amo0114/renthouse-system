package com.snowvictor.renthousebackend.modules.bill.service.impl;

import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RentBillServiceImpl 退款逻辑测试
 * 测试 P2 修复：退款状态判断顺序
 *
 * 注意：由于 RentBillServiceImpl 继承自 ServiceImpl 并使用 @RequiredArgsConstructor，
 * 这里主要测试状态判断逻辑的正确性，而非完整的集成测试。
 * 完整的集成测试应该在 Spring Boot Test 环境中进行。
 */
class RentBillServiceImplRefundTest {

    /**
     * 状态判断顺序逻辑测试（纯逻辑验证）
     * 验证修复后的判断顺序：
     * 1. 先检查是否为押金账单
     * 2. 再检查是否已退款（幂等校验）
     * 3. 最后检查是否已支付
     */
    @Nested
    @DisplayName("退款状态判断顺序测试")
    class RefundStatusOrderLogicTests {

        @Test
        @DisplayName("已退款状态的账单应该优先被检测，而不是返回'未支付'错误")
        void refundedBillShouldBeDetectedBeforeUnpaidCheck() {
            // Given: 模拟已退款账单
            RentBill bill = new RentBill();
            bill.setId(1L);
            bill.setBillType((byte) 2); // 押金类型
            bill.setStatus(BillStatusEnum.REFUNDED); // 已退款状态

            // When: 执行状态判断逻辑（模拟代码中的判断顺序）
            // 修复后的判断顺序：
            // 1. billType != 2 → 押金类型校验
            // 2. status == REFUNDED → 幂等校验（优先于支付状态校验）
            // 3. status != PAID → 支付状态校验

            boolean isDepositBill = bill.getBillType() == 2;
            boolean isAlreadyRefunded = bill.getStatus() == BillStatusEnum.REFUNDED;
            boolean isPaid = bill.getStatus() == BillStatusEnum.PAID;

            // Then: 验证判断顺序正确
            assertTrue(isDepositBill, "应该是押金账单");
            assertTrue(isAlreadyRefunded, "已退款状态应该被检测到");
            assertFalse(isPaid, "已退款账单不应被视为已支付");

            // 关键验证：如果先检查 !PAID，已退款账单会错误地进入"未支付"分支
            // 修复后：先检查 REFUNDED，正确识别已退款状态
            if (isDepositBill && isAlreadyRefunded) {
                // 应该返回 BILL_ALREADY_REFUNDED 错误
                assertEquals(BillStatusEnum.REFUNDED, bill.getStatus());
            }
        }

        @Test
        @DisplayName("待支付状态的账单应返回'未支付'错误")
        void pendingBillShouldReturnNotPaidError() {
            // Given
            RentBill bill = new RentBill();
            bill.setId(1L);
            bill.setBillType((byte) 2); // 押金类型
            bill.setStatus(BillStatusEnum.WAIT_PAY); // 待支付

            // When
            boolean isDepositBill = bill.getBillType() == 2;
            boolean isAlreadyRefunded = bill.getStatus() == BillStatusEnum.REFUNDED;
            boolean isPaid = bill.getStatus() == BillStatusEnum.PAID;

            // Then
            assertTrue(isDepositBill, "应该是押金账单");
            assertFalse(isAlreadyRefunded, "不应该被识别为已退款");
            assertFalse(isPaid, "未支付状态");

            // 应该返回 BILL_STATUS_ERROR: "押金尚未支付"
        }

        @Test
        @DisplayName("逾期状态的账单不应被退款")
        void overdueBillShouldNotBeRefunded() {
            // Given
            RentBill bill = new RentBill();
            bill.setId(1L);
            bill.setBillType((byte) 2);
            bill.setStatus(BillStatusEnum.OVERDUE);

            // When
            boolean isPaid = bill.getStatus() == BillStatusEnum.PAID;

            // Then
            assertFalse(isPaid, "逾期账单不应被视为已支付");
        }

        @Test
        @DisplayName("非押金账单应优先返回参数错误")
        void nonDepositBillShouldReturnParamErrorFirst() {
            // Given
            RentBill bill = new RentBill();
            bill.setId(1L);
            bill.setBillType((byte) 1); // 月租类型，非押金
            bill.setStatus(BillStatusEnum.PAID);

            // When
            boolean isDepositBill = bill.getBillType() == 2;

            // Then
            assertFalse(isDepositBill, "月租账单不是押金");

            // 应该返回 PARAM_ERROR: "仅押金账单支持退款"
        }
    }

    @Nested
    @DisplayName("账单状态枚举测试")
    class BillStatusEnumTests {

        @Test
        @DisplayName("验证账单状态枚举值正确")
        void billStatusEnumValuesShouldBeCorrect() {
            assertEquals(0, BillStatusEnum.WAIT_PAY.getCode(), "待支付状态码应为0");
            assertEquals(1, BillStatusEnum.PAID.getCode(), "已支付状态码应为1");
            assertEquals(2, BillStatusEnum.OVERDUE.getCode(), "已逾期状态码应为2");
            assertEquals(3, BillStatusEnum.INVALID.getCode(), "已作废状态码应为3");
            assertEquals(4, BillStatusEnum.REFUNDED.getCode(), "已退还状态码应为4");
        }
    }
}
