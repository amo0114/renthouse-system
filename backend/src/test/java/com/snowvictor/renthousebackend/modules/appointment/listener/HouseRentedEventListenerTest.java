package com.snowvictor.renthousebackend.modules.appointment.listener;

import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.house.event.HouseRentedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * HouseRentedEventListener 单元测试
 *
 * <p>测试房源租出事件监听器的业务逻辑：
 * <ul>
 *   <li>调用预约取消服务</li>
 *   <li>参数正确传递：houseId、原因文案、cancelBy=0（系统自动）</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class HouseRentedEventListenerTest {

    @Mock
    private AppointmentService appointmentService;

    private HouseRentedEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new HouseRentedEventListener(appointmentService);
    }

    @Nested
    @DisplayName("房源租出事件测试")
    class OnHouseRentedTests {

        @Test
        @DisplayName("调用取消预约服务，传递正确的参数")
        void shouldCallCancelAppointmentsWithCorrectParams() {
            // Given
            HouseRentedEvent event = new HouseRentedEvent(
                    this,
                    100L, // houseId
                    1L, // agreementId
                    1001L, // tenantId
                    2001L, // landlordId
                    LocalDate.now() // startDate
            );

            when(appointmentService.cancelAppointmentsByHouseRented(
                    eq(100L),
                    eq("房源已租出，预约自动取消"),
                    eq((byte) 0)
            )).thenReturn(3);

            // When
            listener.onHouseRented(event);

            // Then
            verify(appointmentService, times(1)).cancelAppointmentsByHouseRented(
                    eq(100L),
                    eq("房源已租出，预约自动取消"),
                    eq((byte) 0)  // 系统自动取消
            );
        }

        @Test
        @DisplayName("没有预约时也正常完成")
        void shouldCompleteWhenNoAppointments() {
            // Given
            HouseRentedEvent event = new HouseRentedEvent(
                    this,
                    100L,
                    1L,
                    1001L,
                    2001L,
                    LocalDate.now()
            );

            when(appointmentService.cancelAppointmentsByHouseRented(anyLong(), anyString(), anyByte()))
                    .thenReturn(0);

            // When
            listener.onHouseRented(event);

            // Then: 正常完成，不抛异常
            verify(appointmentService, times(1)).cancelAppointmentsByHouseRented(
                    eq(100L),
                    anyString(),
                    anyByte()
            );
        }

        @Test
        @DisplayName("取消预约失败时抛出异常触发事务回滚")
        void shouldThrowExceptionWhenCancelFails() {
            // Given
            HouseRentedEvent event = new HouseRentedEvent(
                    this,
                    100L,
                    1L,
                    1001L,
                    2001L,
                    LocalDate.now()
            );

            when(appointmentService.cancelAppointmentsByHouseRented(anyLong(), anyString(), anyByte()))
                    .thenThrow(new RuntimeException("预约取消失败"));

            // When & Then: 应抛出异常，触发 BEFORE_COMMIT 回滚
            org.junit.jupiter.api.Assertions.assertThrows(
                    RuntimeException.class,
                    () -> listener.onHouseRented(event)
            );
        }
    }
}
