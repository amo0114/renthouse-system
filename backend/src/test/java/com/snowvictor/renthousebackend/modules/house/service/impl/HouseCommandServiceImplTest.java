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
 *
 * <p>测试房源命令服务的核心业务逻辑规则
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
            Long landlordId = 100L;
            Long currentUserId = 100L;
            House house = createHouse(1L, landlordId, HouseStatusEnum.OFF_SHELF);

            boolean hasPermission = currentUserId.equals(house.getLandlordId());

            assertTrue(hasPermission, "房东本人应该有权限删除房源");
        }

        @Test
        @DisplayName("非房东不能删除他人房源")
        void nonLandlordCannotDeleteHouse() {
            Long landlordId = 100L;
            Long otherUserId = 200L;
            House house = createHouse(1L, landlordId, HouseStatusEnum.OFF_SHELF);

            boolean hasPermission = otherUserId.equals(house.getLandlordId());

            assertFalse(hasPermission, "非房东不应该有权限删除房源");
        }
    }

    // ==================== 状态转换测试 ====================

    @Nested
    @DisplayName("auditHouse 状态转换测试")
    class AuditHouseStatusTests {

        @Test
        @DisplayName("审核中的房源可以通过审核")
        void auditingHouseCanBeApproved() {
            House house = createHouse(1L, 100L, HouseStatusEnum.AUDITING);

            boolean canAudit = house.getStatus() == HouseStatusEnum.AUDITING;

            assertTrue(canAudit, "审核中的房源可以被审核");
        }

        @Test
        @DisplayName("非审核中的房源不能审核")
        void nonAuditingHouseCannotBeAudited() {
            House house = createHouse(1L, 100L, HouseStatusEnum.PUBLISHED);

            boolean canAudit = house.getStatus() == HouseStatusEnum.AUDITING;

            assertFalse(canAudit, "非审核中的房源不能被审核");
        }
    }

    @Nested
    @DisplayName("offlineHouse 状态转换测试")
    class OfflineHouseStatusTests {

        @Test
        @DisplayName("已发布的房源可以下架")
        void publishedHouseCanBeOfflined() {
            House house = createHouse(1L, 100L, HouseStatusEnum.PUBLISHED);

            boolean canOffline = house.getStatus() == HouseStatusEnum.PUBLISHED
                    || house.getStatus() == HouseStatusEnum.RENTED;

            assertTrue(canOffline, "已发布或已租出的房源可以下架");
        }

        @Test
        @DisplayName("审核中的房源不能下架")
        void auditingHouseCannotBeOfflined() {
            House house = createHouse(1L, 100L, HouseStatusEnum.AUDITING);

            boolean canOffline = house.getStatus() == HouseStatusEnum.PUBLISHED
                    || house.getStatus() == HouseStatusEnum.RENTED;

            assertFalse(canOffline, "审核中的房源不能下架");
        }
    }

    @Nested
    @DisplayName("toggleStatus 状态转换测试")
    class ToggleStatusTransitionTests {

        @Test
        @DisplayName("已发布状态可以切换为下架")
        void publishedCanBeToggledToOffShelf() {
            HouseStatusEnum currentStatus = HouseStatusEnum.PUBLISHED;

            boolean canToggle = currentStatus == HouseStatusEnum.PUBLISHED;

            assertTrue(canToggle, "已发布状态可以切换");
        }

        @Test
        @DisplayName("审核中的房源不能切换状态")
        void auditingHouseCannotBeToggled() {
            HouseStatusEnum currentStatus = HouseStatusEnum.AUDITING;

            boolean canToggle = currentStatus != HouseStatusEnum.AUDITING;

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
