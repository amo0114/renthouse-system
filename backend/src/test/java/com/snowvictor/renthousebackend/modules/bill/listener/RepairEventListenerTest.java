package com.snowvictor.renthousebackend.modules.bill.listener;

import com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder;
import com.snowvictor.renthousebackend.modules.repair.event.RepairCompletedEvent;
import com.snowvictor.renthousebackend.modules.repair.service.RepairOrderService;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * RepairEventListener 单元测试
 *
 * <p>测试报修事件监听器的业务逻辑分支：
 * <ul>
 *   <li>租客承担金额条件判断</li>
 *   <li>工单不存在时抛异常（BEFORE_COMMIT 回滚语义）</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class RepairEventListenerTest {

    @Mock
    private RentBillService rentBillService;

    @Mock
    private RepairOrderService repairOrderService;

    private RepairEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new RepairEventListener(rentBillService, repairOrderService);
    }

    @Nested
    @DisplayName("报修完成事件测试")
    class OnRepairCompletedTests {

        @Test
        @DisplayName("租客承担金额大于0时创建维修账单")
        void shouldCreateRepairBillWhenTenantAmountGreaterThanZero() {
            // Given
            RepairOrder repairOrder = new RepairOrder();
            repairOrder.setId(1L);
            repairOrder.setTitle("水管漏水维修");

            when(repairOrderService.getById(1L)).thenReturn(repairOrder);

            RepairCompletedEvent event = new RepairCompletedEvent(
                    this,
                    1L, // repairOrderId
                    100L, // agreementId
                    200L, // houseId
                    1001L, // tenantId
                    2001L, // landlordId
                    new BigDecimal("150.00"), // tenantAmount
                    "水管漏水维修"
            );

            // When
            listener.onRepairCompleted(event);

            // Then
            verify(rentBillService, times(1)).createRepairBill(eq(repairOrder), eq(new BigDecimal("150.00")));
        }

        @Test
        @DisplayName("租客承担金额为0时不创建账单")
        void shouldNotCreateBillWhenTenantAmountIsZero() {
            // Given
            RepairCompletedEvent event = new RepairCompletedEvent(
                    this,
                    1L,
                    100L,
                    200L,
                    1001L,
                    2001L,
                    BigDecimal.ZERO, // tenantAmount = 0
                    "水管漏水维修"
            );

            // When
            listener.onRepairCompleted(event);

            // Then
            verify(rentBillService, never()).createRepairBill(any(), any());
            verify(repairOrderService, never()).getById(any());
        }

        @Test
        @DisplayName("租客承担金额为null时不创建账单")
        void shouldNotCreateBillWhenTenantAmountIsNull() {
            // Given
            RepairCompletedEvent event = new RepairCompletedEvent(
                    this,
                    1L,
                    100L,
                    200L,
                    1001L,
                    2001L,
                    null, // tenantAmount = null
                    "水管漏水维修"
            );

            // When
            listener.onRepairCompleted(event);

            // Then
            verify(rentBillService, never()).createRepairBill(any(), any());
            verify(repairOrderService, never()).getById(any());
        }

        @Test
        @DisplayName("租客承担金额为负数时不创建账单")
        void shouldNotCreateBillWhenTenantAmountIsNegative() {
            // Given
            RepairCompletedEvent event = new RepairCompletedEvent(
                    this,
                    1L,
                    100L,
                    200L,
                    1001L,
                    2001L,
                    new BigDecimal("-50.00"), // tenantAmount < 0
                    "水管漏水维修"
            );

            // When
            listener.onRepairCompleted(event);

            // Then
            verify(rentBillService, never()).createRepairBill(any(), any());
            verify(repairOrderService, never()).getById(any());
        }

        @Test
        @DisplayName("工单不存在时抛异常触发事务回滚")
        void shouldThrowExceptionWhenRepairOrderNotFound() {
            // Given
            when(repairOrderService.getById(1L)).thenReturn(null);

            RepairCompletedEvent event = new RepairCompletedEvent(
                    this,
                    1L, // repairOrderId
                    100L,
                    200L,
                    1001L,
                    2001L,
                    new BigDecimal("150.00"),
                    "水管漏水维修"
            );

            // When & Then: 应抛出异常，触发 BEFORE_COMMIT 回滚
            assertThrows(IllegalStateException.class, () -> listener.onRepairCompleted(event));

            // 验证没有创建账单
            verify(rentBillService, never()).createRepairBill(any(), any());
        }
    }
}
