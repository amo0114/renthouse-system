package com.snowvictor.renthousebackend.modules.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
     * 房源状态分布
     */
    @Data
    @Schema(description = "房源状态分布")
    public  class HouseStatusVO {

        @Schema(description = "已发布数量", example = "10")
        private Integer published;

        @Schema(description = "待审核数量", example = "5")
        private Integer pending;

        @Schema(description = "已租出数量", example = "30")
        private Integer rented;

        @Schema(description = "已下架数量", example = "5")
        private Integer offline;
    }