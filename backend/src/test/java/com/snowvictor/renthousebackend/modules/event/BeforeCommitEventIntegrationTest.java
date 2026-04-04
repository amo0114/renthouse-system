package com.snowvictor.renthousebackend.modules.event;

import com.snowvictor.renthousebackend.modules.agreement.event.AgreementSignedEvent;
import com.snowvictor.renthousebackend.modules.bill.context.DepositBillContext;
import com.snowvictor.renthousebackend.modules.bill.context.RentBillContext;
import com.snowvictor.renthousebackend.modules.bill.listener.AgreementEventListener;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * BEFORE_COMMIT 事务语义集成测试
 *
 * <p>验证 @TransactionalEventListener(phase = BEFORE_COMMIT) 的行为：
 * <ul>
 *   <li>监听器抛异常时，整个事务应该回滚</li>
 *   <li>账单创建失败时，合同签署也应该失败</li>
 * </ul>
 *
 * <p>注意：由于 BEFORE_COMMIT 监听器在事务提交前执行，
 * 抛出异常会触发事务回滚。这里直接测试监听器的异常传播行为。
 */
@SpringBootTest
class BeforeCommitEventIntegrationTest {

    @Autowired
    private AgreementEventListener agreementEventListener;

    @MockBean
    private RentBillService rentBillService;

    @Nested
    @DisplayName("BEFORE_COMMIT 异常传播测试")
    class BeforeCommitExceptionTests {

        @Test
        @DisplayName("账单创建失败时监听器抛出异常")
        void shouldThrowExceptionWhenBillCreationFails() {
            // Given: 模拟押金账单创建失败
            doThrow(new RuntimeException("数据库连接失败"))
                    .when(rentBillService).createDepositBill(any(DepositBillContext.class));

            // When: 发布合同签署事件
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y1f3",
                    new BigDecimal("3000"), // 有押金
                    new BigDecimal("3000")
            );

            // Then: 监听器应该抛出异常
            assertThrows(RuntimeException.class, () -> {
                agreementEventListener.onAgreementSigned(event);
            });

            // 验证押金账单服务被调用了
            verify(rentBillService, times(1)).createDepositBill(any(DepositBillContext.class));
            // 验证租金账单服务没有被调用（因为押金账单失败了）
            verify(rentBillService, never()).createRentBill(any(RentBillContext.class), anyString(), anyInt());
        }

        @Test
        @DisplayName("租金账单创建失败时监听器抛出异常")
        void shouldThrowExceptionWhenRentBillCreationFails() {
            // Given: 模拟押金账单成功，租金账单失败
            doNothing().when(rentBillService).createDepositBill(any(DepositBillContext.class));
            doThrow(new RuntimeException("租金账单创建失败"))
                    .when(rentBillService).createRentBill(any(RentBillContext.class), anyString(), anyInt());

            // When: 发布合同签署事件
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y1f3",
                    new BigDecimal("3000"),
                    new BigDecimal("3000")
            );

            // Then: 监听器应该抛出异常
            assertThrows(RuntimeException.class, () -> {
                agreementEventListener.onAgreementSigned(event);
            });

            // 验证押金账单被创建了
            verify(rentBillService, times(1)).createDepositBill(any(DepositBillContext.class));
            // 验证租金账单被尝试创建了
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), anyString(), anyInt());
        }

        @Test
        @DisplayName("所有账单创建成功时监听器正常完成")
        @Transactional
        void shouldCompleteWhenAllBillsCreated() {
            // Given: 模拟所有账单创建成功
            doNothing().when(rentBillService).createDepositBill(any(DepositBillContext.class));
            doNothing().when(rentBillService).createRentBill(any(RentBillContext.class), anyString(), anyInt());

            // When: 发布合同签署事件
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y1f3",
                    new BigDecimal("3000"),
                    new BigDecimal("3000")
            );

            // Then: 监听器正常完成，不抛异常
            assertDoesNotThrow(() -> {
                agreementEventListener.onAgreementSigned(event);
            });

            // 验证两个账单都被创建了
            verify(rentBillService, times(1)).createDepositBill(any(DepositBillContext.class));
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), anyString(), eq(3));
        }

        @Test
        @DisplayName("无押金时跳过押金账单创建")
        @Transactional
        void shouldSkipDepositBillWhenNoDeposit() {
            // Given: 模拟租金账单创建成功
            doNothing().when(rentBillService).createRentBill(any(RentBillContext.class), anyString(), anyInt());

            // When: 发布合同签署事件（无押金）
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y1f3",
                    BigDecimal.ZERO, // 无押金
                    new BigDecimal("3000")
            );

            // Then: 监听器正常完成
            assertDoesNotThrow(() -> {
                agreementEventListener.onAgreementSigned(event);
            });

            // 验证没有创建押金账单
            verify(rentBillService, never()).createDepositBill(any(DepositBillContext.class));
            // 验证只创建了租金账单
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), anyString(), anyInt());
        }
    }
}
