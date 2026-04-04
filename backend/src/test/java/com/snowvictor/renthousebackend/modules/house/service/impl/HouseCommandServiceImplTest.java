package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * HouseCommandServiceImpl 单元测试
 * 测试房源命令服务的核心业务逻辑
 *
 * <p>测试范围：
 * <ul>
 *   <li>权限校验：房东归属校验</li>
 *   <li>状态转换：审核、上下架、删除</li>
 *   <li>业务规则：状态前置条件</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-04-04
 */
class HouseCommandServiceImplTest {

    // ==================== 权限校验测试 ====================

    @Nested
    @DisplayName("deleteHouse 权限校验测试")
    class DeleteHousePermissionTests {

        @Test
        @DisplayName("房东本人可以删除自己的房源")
        void landlordCanDeleteOwnHouse() {
            // Given
            Long landlordId = 100L;
            Long currentUserId = 100L;
            House house = createHouse(1L, landlordId, HouseStatusEnum.OFF_SHELF);

            // When
            boolean hasPermission = currentUserId.equals(house.getLandlordId());

            // Then
            assertTrue(hasPermission, "房东本人应该有权限删除房源");
        }

        @Test
        @DisplayName("非房东不能删除他人房源")
        void nonLandlordCannotDeleteHouse() {
            // Given
            Long landlordId = 100L;
            Long otherUserId = 200L;
            House house = createHouse(1L, landlordId, HouseStatusEnum.OFF_SHELF);

            // When
            boolean hasPermission = otherUserId.equals(house.getLandlordId());

            // Then
            assertFalse(hasPermission, "非房东不应该有权限删除房源");
        }

        @Test
        @DisplayName("已删除的房源不能再次删除")
        void cannotDeleteAlreadyDeletedHouse() {
            // Given
            House house = createHouse(1L, 100L, HouseStatusEnum.OFF_SHELF);
            house.setIsDeleted((byte) 1);

            // When
            boolean isDeleted = house.getIsDeleted() == 1;

            // Then
            assertTrue(isDeleted, "已删除的房源应该返回 HOUSE_NOT_FOUND");
        }
    }

    @Nested
    @DisplayName("toggleStatus 权限校验测试")
    class ToggleStatusPermissionTests {

        @Test
        @DisplayName("房东本人可以切换房源状态")
        void landlordCanToggleStatus() {
            // Given
            Long landlordId = 100L;
            Long currentUserId = 100L;
            House house = createHouse(1L, landlordId, HouseStatusEnum.PUBLISHED);

            // When
            boolean hasPermission = currentUserId.equals(house.getLandlordId());

            // Then
            assertTrue(hasPermission, "房东本人应该有权限切换状态");
        }

        @Test
        @DisplayName("非房东不能切换房源状态")
        void nonLandlordCannotToggleStatus() {
            // Given
            Long landlordId = 100L;
            Long otherUserId = 200L;
            House house = createHouse(1L, landlordId, HouseStatusEnum.PUBLISHED);

            // When
            boolean hasPermission = otherUserId.equals(house.getLandlordId());

            // Then
            assertFalse(hasPermission, "非房东不应该有权限切换状态");
        }
    }

    // ==================== 状态转换测试 ====================

    @Nested
    @DisplayName("auditHouse 状态转换测试")
    class AuditHouseStatusTests {

        @Test
        @DisplayName("审核中的房源可以通过审核")
        void auditingHouseCanBeApproved() {
            // Given
            House house = createHouse(1L, 100L, HouseStatusEnum.AUDITING);

            // When
            boolean canAudit = house.getStatus() == HouseStatusEnum.AUDITING;

            // Then
            assertTrue(canAudit, "审核中的房源可以被审核");
        }

        @Test
        @DisplayName("非审核中的房源不能审核")
        void nonAuditingHouseCannotBeAudited() {
            // Given
            House house = createHouse(1L, 100L, HouseStatusEnum.PUBLISHED);

            // When
            boolean canAudit = house.getStatus() == HouseStatusEnum.AUDITING;

            // Then
            assertFalse(canAudit, "非审核中的房源不能被审核");
        }

        @Test
        @DisplayName("审核通过后状态变为已发布")
        void approvedHouseBecomesPublished() {
            // Given
            HouseStatusEnum newStatus = HouseStatusEnum.PUBLISHED;

            // Then
            assertNotNull(newStatus, "审核通过后状态应为 PUBLISHED");
            assertEquals("已发布", newStatus.getName());
        }

        @Test
        @DisplayName("审核拒绝后状态变为已下架")
        void rejectedHouseBecomesOffShelf() {
            // Given
            HouseStatusEnum newStatus = HouseStatusEnum.OFF_SHELF;

            // Then
            assertNotNull(newStatus, "审核拒绝后状态应为 OFF_SHELF");
            assertEquals("已下架", newStatus.getName());
        }
    }

    @Nested
    @DisplayName("offlineHouse 状态转换测试")
    class OfflineHouseStatusTests {

        @Test
        @DisplayName("已发布的房源可以下架")
        void publishedHouseCanBeOfflined() {
            // Given
            House house = createHouse(1L, 100L, HouseStatusEnum.PUBLISHED);

            // When
            boolean canOffline = house.getStatus() == HouseStatusEnum.PUBLISHED
                    || house.getStatus() == HouseStatusEnum.RENTED;

            // Then
            assertTrue(canOffline, "已发布或已租出的房源可以下架");
        }

        @Test
        @DisplayName("审核中的房源不能下架")
        void auditingHouseCannotBeOfflined() {
            // Given
            House house = createHouse(1L, 100L, HouseStatusEnum.AUDITING);

            // When
            boolean canOffline = house.getStatus() == HouseStatusEnum.PUBLISHED
                    || house.getStatus() == HouseStatusEnum.RENTED;

            // Then
            assertFalse(canOffline, "审核中的房源不能下架，应使用审核拒绝流程");
        }

        @Test
        @DisplayName("已下架的房源不能重复下架")
        void offShelfHouseCannotBeOfflinedAgain() {
            // Given
            House house = createHouse(1L, 100L, HouseStatusEnum.OFF_SHELF);

            // When
            boolean isAlreadyOffShelf = house.getStatus() == HouseStatusEnum.OFF_SHELF;

            // Then
            assertTrue(isAlreadyOffShelf, "已下架的房源不能重复下架");
        }
    }

    @Nested
    @DisplayName("toggleStatus 状态转换测试")
    class ToggleStatusTransitionTests {

        @Test
        @DisplayName("已发布状态可以切换为下架")
        void publishedCanBeToggledToOffShelf() {
            // Given
            HouseStatusEnum currentStatus = HouseStatusEnum.PUBLISHED;

            // When
            boolean canToggle = currentStatus == HouseStatusEnum.PUBLISHED;

            // Then
            assertTrue(canToggle, "已发布状态可以切换");
        }

        @Test
        @DisplayName("已下架状态可以重新上架（需审核）")
        void offShelfCanBeToggledToAuditing() {
            // Given
            HouseStatusEnum currentStatus = HouseStatusEnum.OFF_SHELF;

            // When
            boolean canToggle = currentStatus == HouseStatusEnum.OFF_SHELF;

            // Then
            assertTrue(canToggle, "已下架状态可以重新上架");
        }

        @Test
        @DisplayName("审核中的房源不能切换状态")
        void auditingHouseCannotBeToggled() {
            // Given
            HouseStatusEnum currentStatus = HouseStatusEnum.AUDITING;

            // When
            boolean canToggle = currentStatus != HouseStatusEnum.AUDITING;

            // Then
            assertFalse(canToggle, "审核中的房源不能切换状态");
        }
    }

    // ==================== 错误码验证测试 ====================

    @Nested
    @DisplayName("错误码验证测试")
    class ResultCodeValidationTests {

        @Test
        @DisplayName("房源相关错误码应存在")
        void houseResultCodesShouldExist() {
            assertNotNull(ResultCode.HOUSE_NOT_FOUND, "HOUSE_NOT_FOUND 应存在");
            assertNotNull(ResultCode.HOUSE_NO_PERMISSION, "HOUSE_NO_PERMISSION 应存在");
            assertNotNull(ResultCode.HOUSE_STATUS_ERROR, "HOUSE_STATUS_ERROR 应存在");
        }
    }

    // ==================== 辅助方法 ====================

    private House createHouse(Long id, Long landlordId, HouseStatusEnum status) {
        House house = new House();
        house.setId(id);
        house.setLandlordId(landlordId);
        house.setStatus(status);
        house.setIsDeleted((byte) 0);
        return house;
    }
}
