package com.snowvictor.renthousebackend.modules.ai.security;

import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ToolAccessCheckerTest {

    private HouseService houseService;
    private AppointmentService appointmentService;
    private ToolAccessChecker checker;

    @BeforeEach
    void setUp() {
        houseService = mock(HouseService.class);
        appointmentService = mock(AppointmentService.class);
        checker = new ToolAccessChecker(houseService, appointmentService);
    }

    @Test
    void checkAppointmentAccess_nullId_rejects() {
        assertThat(checker.checkAppointmentAccess(UserRoleEnum.TENANT, 1L, null)).contains("预约ID");
    }

    @Test
    void checkAppointmentAccess_admin_alwaysAllowed() {
        assertThat(checker.checkAppointmentAccess(UserRoleEnum.ADMIN, 9L, 100L)).isNull();
    }

    @Test
    void checkAppointmentAccess_tenant_ownerMatch_allows() {
        Appointment ap = new Appointment().setUserId(42L).setLandlordId(7L);
        when(appointmentService.getById(100L)).thenReturn(ap);

        assertThat(checker.checkAppointmentAccess(UserRoleEnum.TENANT, 42L, 100L)).isNull();
    }

    @Test
    void checkAppointmentAccess_tenant_ownerMismatch_denies() {
        Appointment ap = new Appointment().setUserId(99L).setLandlordId(7L);
        when(appointmentService.getById(100L)).thenReturn(ap);

        assertThat(checker.checkAppointmentAccess(UserRoleEnum.TENANT, 42L, 100L))
                .isEqualTo("您无权访问该预约。");
    }

    @Test
    void checkAppointmentAccess_landlord_ownerMismatch_denies() {
        Appointment ap = new Appointment().setUserId(42L).setLandlordId(99L);
        when(appointmentService.getById(100L)).thenReturn(ap);

        assertThat(checker.checkAppointmentAccess(UserRoleEnum.LANDLORD, 7L, 100L))
                .isEqualTo("您无权访问该预约。");
    }

    @Test
    void checkAppointmentAccess_missing_denies() {
        when(appointmentService.getById(100L)).thenReturn(null);
        assertThat(checker.checkAppointmentAccess(UserRoleEnum.TENANT, 1L, 100L))
                .isEqualTo("预约不存在。");
    }
}
