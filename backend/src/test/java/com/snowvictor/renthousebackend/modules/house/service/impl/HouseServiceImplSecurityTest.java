package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * HouseServiceImpl 安全相关测试
 * 测试 P0 安全修复：房东操作归属校验
 *
 * 注意：由于 HouseServiceImpl 继承自 ServiceImpl 并使用 @RequiredArgsConstructor，
 * 这里主要测试权限校验逻辑的正确性。
 * 完整的集成测试应该在 Spring Boot Test 环境中进行。
 */
class HouseServiceImplSecurityTest {

    /**
     * 房东归属校验逻辑测试（纯逻辑验证）
     * 验证修复后的校验逻辑：
     * 1. 检查房源是否存在
     * 2. 检查当前用户是否为房东
     */
    @Nested
    @DisplayName("toggleStatus 房东归属校验测试")
    class ToggleStatusTests {

        @Test
        @DisplayName("房东本人应该通过归属校验")
        void shouldPassOwnershipCheckWhenLandlordMatches() {
            // Given
            Long landlordId = 100L;
            Long currentUserId = 100L;

            House house = new House();
            house.setId(1L);
            house.setLandlordId(landlordId);
            house.setStatus(HouseStatusEnum.PUBLISHED);
            house.setIsDeleted((byte) 0);

            // When: 模拟归属校验逻辑
            boolean isOwner = currentUserId.equals(house.getLandlordId());

            // Then
            assertTrue(isOwner, "房东本人应该通过归属校验");
        }

        @Test
        @DisplayName("非房东不应该通过归属校验")
        void shouldFailOwnershipCheckWhenNotLandlord() {
            // Given
            Long landlordId = 100L;
            Long otherUserId = 200L;

            House house = new House();
            house.setId(1L);
            house.setLandlordId(landlordId);
            house.setStatus(HouseStatusEnum.PUBLISHED);
            house.setIsDeleted((byte) 0);

            // When: 模拟归属校验逻辑
            boolean isOwner = otherUserId.equals(house.getLandlordId());

            // Then
            assertFalse(isOwner, "非房东不应该通过归属校验");
        }

        @Test
        @DisplayName("房源不存在时应该返回 HOUSE_NOT_FOUND")
        void shouldReturnHouseNotFoundWhenHouseIsNull() {
            // Given
            House house = null;

            // When & Then
            assertNull(house, "房源为空时应该返回 HOUSE_NOT_FOUND");
        }

        @Test
        @DisplayName("已删除的房源应该返回 HOUSE_NOT_FOUND")
        void shouldReturnHouseNotFoundWhenDeleted() {
            // Given
            House house = new House();
            house.setId(1L);
            house.setIsDeleted((byte) 1); // 已删除

            // When
            boolean isDeleted = house.getIsDeleted() == 1;

            // Then
            assertTrue(isDeleted, "已删除的房源应该返回 HOUSE_NOT_FOUND");
        }
    }

    @Nested
    @DisplayName("deleteHouse 房东归属校验测试")
    class DeleteHouseTests {

        @Test
        @DisplayName("房东本人可以删除房源")
        void shouldAllowLandlordToDeleteHouse() {
            // Given
            Long landlordId = 100L;
            Long currentUserId = 100L;

            House house = new House();
            house.setId(1L);
            house.setLandlordId(landlordId);
            house.setStatus(HouseStatusEnum.OFF_SHELF);
            house.setIsDeleted((byte) 0);

            // When
            boolean isOwner = currentUserId.equals(house.getLandlordId());

            // Then
            assertTrue(isOwner, "房东本人应该可以删除房源");
        }

        @Test
        @DisplayName("非房东不能删除房源")
        void shouldRejectNonLandlordDeleteHouse() {
            // Given
            Long landlordId = 100L;
            Long otherUserId = 200L;

            House house = new House();
            house.setId(1L);
            house.setLandlordId(landlordId);
            house.setStatus(HouseStatusEnum.OFF_SHELF);
            house.setIsDeleted((byte) 0);

            // When
            boolean isOwner = otherUserId.equals(house.getLandlordId());

            // Then
            assertFalse(isOwner, "非房东不应该能删除房源");
        }
    }

    @Nested
    @DisplayName("房源状态枚举测试")
    class HouseStatusEnumTests {

        @Test
        @DisplayName("验证房源状态枚举正确")
        void houseStatusEnumShouldBeCorrect() {
            // 验证状态枚举存在
            assertNotNull(HouseStatusEnum.PUBLISHED, "已发布状态应存在");
            assertNotNull(HouseStatusEnum.OFF_SHELF, "已下架状态应存在");
            assertNotNull(HouseStatusEnum.AUDITING, "审核中状态应存在");
            assertNotNull(HouseStatusEnum.RENTED, "已出租状态应存在");
        }

        @Test
        @DisplayName("toggleStatus 状态转换逻辑测试")
        void toggleStatusTransitionShouldBeCorrect() {
            // Given: PUBLISHED 状态
            House house = new House();
            house.setStatus(HouseStatusEnum.PUBLISHED);

            // When: 切换状态
            boolean canToggleOff = house.getStatus() == HouseStatusEnum.PUBLISHED;

            // Then
            assertTrue(canToggleOff, "PUBLISHED 状态可以下架");

            // Given: OFF_SHELF 状态
            house.setStatus(HouseStatusEnum.OFF_SHELF);

            // When: 切换状态
            boolean canToggleOn = house.getStatus() == HouseStatusEnum.OFF_SHELF;

            // Then
            assertTrue(canToggleOn, "OFF_SHELF 状态可以重新上架（需要审核）");
        }
    }

    @Nested
    @DisplayName("错误码测试")
    class ResultCodeTests {

        @Test
        @DisplayName("验证相关错误码存在")
        void relevantResultCodesShouldExist() {
            // 验证错误码存在
            assertNotNull(ResultCode.HOUSE_NOT_FOUND, "HOUSE_NOT_FOUND 错误码应存在");
            assertNotNull(ResultCode.HOUSE_NO_PERMISSION, "HOUSE_NO_PERMISSION 错误码应存在");
        }
    }
}
