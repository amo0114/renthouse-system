package com.snowvictor.renthousebackend.modules.system.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileBusinessTypeEnumTest {

    @Test
    @DisplayName("房源图片应允许 20MB 以内文件并拒绝超限文件")
    void shouldApplyTwentyMbLimitForHouseImage() {
        assertTrue(FileBusinessTypeEnum.HOUSE_IMAGE.isSizeAllowed(20L * 1024 * 1024));
        assertFalse(FileBusinessTypeEnum.HOUSE_IMAGE.isSizeAllowed(20L * 1024 * 1024 + 1));
    }
}
