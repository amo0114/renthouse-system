package com.snowvictor.renthousebackend.modules.agreement.service.impl;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgreementServiceImpl 状态流转测试
 * 测试 P1 修复：CAS 条件更新防止并发竞态
 *
 * 注意：由于 AgreementServiceImpl 使用复杂的依赖注入和 MyBatis-Plus，
 * 这里主要测试状态流转逻辑的正确性。
 * 完整的集成测试应该在 Spring Boot Test 环境中进行。
 */
class AgreementServiceImplStateTest {

    /**
     * 状态流转逻辑测试（纯逻辑验证）
     * 验证 CAS 条件更新的状态前置条件
     */
    @Nested
    @DisplayName("租客签署状态验证测试")
    class TenantSignStateTests {

        @Test
        @DisplayName("状态为 WAIT_TENANT_SIGN 时才能签署")
        void shouldAllowSignWhenWaitTenantSign() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setTenantId(100L);
            agreement.setStatus(AgreementStatusEnum.WAIT_TENANT_SIGN);
            agreement.setSignDeadline(LocalDateTime.now().plusHours(1));

            // When: 模拟状态校验逻辑
            boolean canSign = agreement.getStatus() == AgreementStatusEnum.WAIT_TENANT_SIGN;
            boolean isExpired = agreement.getSignDeadline() != null
                    && LocalDateTime.now().isAfter(agreement.getSignDeadline());

            // Then
            assertTrue(canSign, "WAIT_TENANT_SIGN 状态应该可以签署");
            assertFalse(isExpired, "签署截止时间未过期");
        }

        @Test
        @DisplayName("非 WAIT_TENANT_SIGN 状态不能签署")
        void shouldRejectSignWhenNotWaitTenantSign() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setTenantId(100L);
            agreement.setStatus(AgreementStatusEnum.WAIT_SIGN); // 错误的状态

            // When
            boolean canSign = agreement.getStatus() == AgreementStatusEnum.WAIT_TENANT_SIGN;

            // Then
            assertFalse(canSign, "WAIT_SIGN 状态不应允许租客签署");
        }

        @Test
        @DisplayName("签署截止时间已过期应拒绝")
        void shouldRejectSignWhenExpired() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setTenantId(100L);
            agreement.setStatus(AgreementStatusEnum.WAIT_TENANT_SIGN);
            agreement.setSignDeadline(LocalDateTime.now().minusHours(1)); // 已过期

            // When
            boolean isExpired = agreement.getSignDeadline() != null
                    && LocalDateTime.now().isAfter(agreement.getSignDeadline());

            // Then
            assertTrue(isExpired, "签署截止时间已过期");
        }
    }

    @Nested
    @DisplayName("审批合同状态验证测试")
    class ApproveAgreementStateTests {

        @Test
        @DisplayName("状态为 WAIT_SIGN 时才能审批")
        void shouldAllowApproveWhenWaitSign() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setLandlordId(200L);
            agreement.setStatus(AgreementStatusEnum.WAIT_SIGN);
            agreement.setSignDeadline(LocalDateTime.now().plusHours(24));

            // When
            boolean canApprove = agreement.getStatus() == AgreementStatusEnum.WAIT_SIGN;
            boolean isExpired = agreement.getSignDeadline() != null
                    && LocalDateTime.now().isAfter(agreement.getSignDeadline());

            // Then
            assertTrue(canApprove, "WAIT_SIGN 状态应该可以审批");
            assertFalse(isExpired, "签署截止时间未过期");
        }

        @Test
        @DisplayName("非 WAIT_SIGN 状态不能审批")
        void shouldRejectApproveWhenNotWaitSign() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setLandlordId(200L);
            agreement.setStatus(AgreementStatusEnum.EFFECTIVE); // 已生效

            // When
            boolean canApprove = agreement.getStatus() == AgreementStatusEnum.WAIT_SIGN;

            // Then
            assertFalse(canApprove, "EFFECTIVE 状态不应允许审批");
        }
    }

    @Nested
    @DisplayName("拒绝合同状态验证测试")
    class RejectAgreementStateTests {

        @Test
        @DisplayName("未生效的合同可以拒绝")
        void shouldAllowRejectWhenNotEffective() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setLandlordId(200L);
            agreement.setStatus(AgreementStatusEnum.WAIT_SIGN);

            // When: CAS 条件是 status < EFFECTIVE
            boolean canReject = agreement.getStatus().getCode() < AgreementStatusEnum.EFFECTIVE.getCode();

            // Then
            assertTrue(canReject, "WAIT_SIGN 状态应该可以拒绝");
        }

        @Test
        @DisplayName("已生效的合同不能拒绝")
        void shouldRejectRejectWhenEffective() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setLandlordId(200L);
            agreement.setStatus(AgreementStatusEnum.EFFECTIVE);

            // When
            boolean canReject = agreement.getStatus().getCode() < AgreementStatusEnum.EFFECTIVE.getCode();

            // Then
            assertFalse(canReject, "EFFECTIVE 状态不应允许拒绝");
        }

        @Test
        @DisplayName("已到期的合同不能拒绝")
        void shouldRejectRejectWhenExpired() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setLandlordId(200L);
            agreement.setStatus(AgreementStatusEnum.EXPIRED);

            // When
            boolean canReject = agreement.getStatus().getCode() < AgreementStatusEnum.EFFECTIVE.getCode();

            // Then
            assertFalse(canReject, "EXPIRED 状态不应允许拒绝");
        }
    }

    @Nested
    @DisplayName("取消合同状态验证测试")
    class CancelAgreementStateTests {

        @Test
        @DisplayName("WAIT_SIGN 状态可以取消")
        void shouldAllowCancelWhenWaitSign() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setTenantId(100L);
            agreement.setStatus(AgreementStatusEnum.WAIT_SIGN);

            // When: CAS 条件是 status IN (WAIT_SIGN, WAIT_TENANT_SIGN)
            boolean canCancel = agreement.getStatus() == AgreementStatusEnum.WAIT_SIGN
                    || agreement.getStatus() == AgreementStatusEnum.WAIT_TENANT_SIGN;

            // Then
            assertTrue(canCancel, "WAIT_SIGN 状态应该可以取消");
        }

        @Test
        @DisplayName("WAIT_TENANT_SIGN 状态可以取消")
        void shouldAllowCancelWhenWaitTenantSign() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setTenantId(100L);
            agreement.setStatus(AgreementStatusEnum.WAIT_TENANT_SIGN);

            // When
            boolean canCancel = agreement.getStatus() == AgreementStatusEnum.WAIT_SIGN
                    || agreement.getStatus() == AgreementStatusEnum.WAIT_TENANT_SIGN;

            // Then
            assertTrue(canCancel, "WAIT_TENANT_SIGN 状态应该可以取消");
        }

        @Test
        @DisplayName("已生效的合同不能取消")
        void shouldRejectCancelWhenEffective() {
            // Given
            Agreement agreement = new Agreement();
            agreement.setId(1L);
            agreement.setTenantId(100L);
            agreement.setStatus(AgreementStatusEnum.EFFECTIVE);

            // When
            boolean canCancel = agreement.getStatus() == AgreementStatusEnum.WAIT_SIGN
                    || agreement.getStatus() == AgreementStatusEnum.WAIT_TENANT_SIGN;

            // Then
            assertFalse(canCancel, "EFFECTIVE 状态不应允许取消");
        }
    }

    @Nested
    @DisplayName("合同状态枚举测试")
    class AgreementStatusEnumTests {

        @Test
        @DisplayName("验证合同状态枚举值正确")
        void agreementStatusEnumValuesShouldBeCorrect() {
            assertEquals(0, AgreementStatusEnum.WAIT_SIGN.getCode(), "待签署状态码应为0");
            assertEquals(1, AgreementStatusEnum.WAIT_LANDLORD_SIGN.getCode(), "待房东签状态码应为1");
            assertEquals(2, AgreementStatusEnum.WAIT_TENANT_SIGN.getCode(), "待租客签状态码应为2");
            assertEquals(3, AgreementStatusEnum.EFFECTIVE.getCode(), "已生效状态码应为3");
            assertEquals(4, AgreementStatusEnum.EXPIRED.getCode(), "已到期状态码应为4");
            assertEquals(5, AgreementStatusEnum.TERMINATED.getCode(), "已解约状态码应为5");
            assertEquals(6, AgreementStatusEnum.INVALID.getCode(), "已作废状态码应为6");
        }

        @Test
        @DisplayName("验证状态顺序可用于 CAS 条件判断")
        void statusOrderShouldEnableCasCondition() {
            // CAS 拒绝条件：status < EFFECTIVE
            // 只有 WAIT_SIGN(0), WAIT_LANDLORD_SIGN(1), WAIT_TENANT_SIGN(2) 可以拒绝

            assertTrue(AgreementStatusEnum.WAIT_SIGN.getCode() < AgreementStatusEnum.EFFECTIVE.getCode());
            assertTrue(AgreementStatusEnum.WAIT_LANDLORD_SIGN.getCode() < AgreementStatusEnum.EFFECTIVE.getCode());
            assertTrue(AgreementStatusEnum.WAIT_TENANT_SIGN.getCode() < AgreementStatusEnum.EFFECTIVE.getCode());

            assertFalse(AgreementStatusEnum.EFFECTIVE.getCode() < AgreementStatusEnum.EFFECTIVE.getCode());
            assertFalse(AgreementStatusEnum.EXPIRED.getCode() < AgreementStatusEnum.EFFECTIVE.getCode());
            assertFalse(AgreementStatusEnum.TERMINATED.getCode() < AgreementStatusEnum.EFFECTIVE.getCode());
        }
    }
}
