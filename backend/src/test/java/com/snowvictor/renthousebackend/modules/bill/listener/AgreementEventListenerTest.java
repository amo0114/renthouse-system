package com.snowvictor.renthousebackend.modules.bill.listener;

import com.snowvictor.renthousebackend.common.compensation.EventCompensationService;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementExpiredEvent;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementSignedEvent;
import com.snowvictor.renthousebackend.modules.agreement.event.AgreementTerminatedEvent;
import com.snowvictor.renthousebackend.modules.bill.context.DepositBillContext;
import com.snowvictor.renthousebackend.modules.bill.context.RentBillContext;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * AgreementEventListener 单元测试
 *
 * <p>测试事件监听器的业务逻辑分支：
 * <ul>
 *   <li>合同签署事件：押金账单创建条件、租金账单创建</li>
 *   <li>合同终止/到期事件：账单作废调用、异常处理、补偿记录创建</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class AgreementEventListenerTest {

    @Mock
    private RentBillService rentBillService;

    @Mock
    private EventCompensationService compensationService;

    private AgreementEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new AgreementEventListener(rentBillService, compensationService);
    }

    @Nested
    @DisplayName("合同签署事件测试")
    class OnAgreementSignedTests {

        @Test
        @DisplayName("押金大于0时创建押金账单和租金账单")
        void shouldCreateBothBillsWhenDepositMoneyGreaterThanZero() {
            // Given
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L, // agreementId
                    100L, // houseId
                    1001L, // tenantId
                    2001L, // landlordId
                    LocalDate.now(), // startDate
                    "y1f3", // payMethod
                    new BigDecimal("3000"), // depositMoney
                    new BigDecimal("3000") // rentMoney
            );

            // When
            listener.onAgreementSigned(event);

            // Then
            verify(rentBillService, times(1)).createDepositBill(any(DepositBillContext.class));
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), any(String.class), eq(3));
        }

        @Test
        @DisplayName("押金为0时不创建押金账单，只创建租金账单")
        void shouldNotCreateDepositBillWhenDepositMoneyIsZero() {
            // Given
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y0f3",
                    BigDecimal.ZERO, // depositMoney = 0
                    new BigDecimal("3000")
            );

            // When
            listener.onAgreementSigned(event);

            // Then
            verify(rentBillService, never()).createDepositBill(any(DepositBillContext.class));
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), any(String.class), eq(3));
        }

        @Test
        @DisplayName("押金为null时不创建押金账单")
        void shouldNotCreateDepositBillWhenDepositMoneyIsNull() {
            // Given
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y1f3",
                    null, // depositMoney = null
                    new BigDecimal("3000")
            );

            // When
            listener.onAgreementSigned(event);

            // Then
            verify(rentBillService, never()).createDepositBill(any(DepositBillContext.class));
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), any(String.class), eq(3));
        }

        @Test
        @DisplayName("payMethod为空时使用默认押一付三")
        void shouldUseDefaultPayMethodWhenPayMethodIsNull() {
            // Given
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    null, // payMethod = null
                    new BigDecimal("3000"),
                    new BigDecimal("3000")
            );

            // When
            listener.onAgreementSigned(event);

            // Then
            // 默认押一付三，payMonths = 3
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), any(String.class), eq(3));
        }

        @Test
        @DisplayName("payMethod非法格式时使用默认押一付三")
        void shouldUseDefaultPayMethodWhenPayMethodIsInvalid() {
            // Given
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "invalid", // 非法格式
                    new BigDecimal("3000"),
                    new BigDecimal("3000")
            );

            // When
            listener.onAgreementSigned(event);

            // Then
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), any(String.class), eq(3));
        }

        @Test
        @DisplayName("押一付一时创建1个月租金账单")
        void shouldCreateOneMonthRentBillWhenPayMethodIsY1F1() {
            // Given
            AgreementSignedEvent event = new AgreementSignedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "y1f1", // 押一付一
                    new BigDecimal("3000"),
                    new BigDecimal("3000")
            );

            // When
            listener.onAgreementSigned(event);

            // Then
            verify(rentBillService, times(1)).createRentBill(any(RentBillContext.class), any(String.class), eq(1));
        }
    }

    @Nested
    @DisplayName("合同终止事件测试")
    class OnAgreementTerminatedTests {

        @Test
        @DisplayName("调用账单作废服务")
        void shouldCallVoidUnpaidBills() {
            // Given
            AgreementTerminatedEvent event = new AgreementTerminatedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "租客提前解约"
            );

            // When
            listener.onAgreementTerminated(event);

            // Then
            verify(rentBillService, times(1)).voidUnpaidBillsByAgreement(1L);
            // 成功时不创建补偿记录
            verify(compensationService, never()).createCompensation(any(), any(), any());
        }

        @Test
        @DisplayName("账单作废失败时创建补偿记录")
        void shouldCreateCompensationRecordWhenVoidUnpaidBillsFails() {
            // Given
            AgreementTerminatedEvent event = new AgreementTerminatedEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L,
                    LocalDate.now(),
                    "租客提前解约"
            );

            // 模拟账单作废抛异常
            doThrow(new RuntimeException("账单服务异常"))
                    .when(rentBillService).voidUnpaidBillsByAgreement(1L);

            // When: 不应抛出异常
            listener.onAgreementTerminated(event);

            // Then: 验证创建了补偿记录
            verify(rentBillService, times(1)).voidUnpaidBillsByAgreement(1L);
            verify(compensationService, times(1)).createCompensation(
                    eq("AGREEMENT_TERMINATED_BILL_VOID"),
                    eq(1L),
                    any()
            );
        }
    }

    @Nested
    @DisplayName("合同到期事件测试")
    class OnAgreementExpiredTests {

        @Test
        @DisplayName("调用账单作废服务")
        void shouldCallVoidUnpaidBills() {
            // Given
            AgreementExpiredEvent event = new AgreementExpiredEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L
            );

            // When
            listener.onAgreementExpired(event);

            // Then
            verify(rentBillService, times(1)).voidUnpaidBillsByAgreement(1L);
            // 成功时不创建补偿记录
            verify(compensationService, never()).createCompensation(any(), any(), any());
        }

        @Test
        @DisplayName("账单作废失败时创建补偿记录")
        void shouldCreateCompensationRecordWhenVoidUnpaidBillsFails() {
            // Given
            AgreementExpiredEvent event = new AgreementExpiredEvent(
                    this,
                    1L,
                    100L,
                    1001L,
                    2001L
            );

            // 模拟账单作废抛异常
            doThrow(new RuntimeException("账单服务异常"))
                    .when(rentBillService).voidUnpaidBillsByAgreement(1L);

            // When: 不应抛出异常
            listener.onAgreementExpired(event);

            // Then: 验证创建了补偿记录
            verify(rentBillService, times(1)).voidUnpaidBillsByAgreement(1L);
            verify(compensationService, times(1)).createCompensation(
                    eq("AGREEMENT_EXPIRED_BILL_VOID"),
                    eq(1L),
                    any()
            );
        }
    }
}
