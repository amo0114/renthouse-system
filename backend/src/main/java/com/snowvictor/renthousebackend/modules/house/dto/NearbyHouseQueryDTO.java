package com.snowvictor.renthousebackend.modules.house.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 附近房源查询 DTO
 */
@Data
@Schema(description = "附近房源查询条件")
public class NearbyHouseQueryDTO {

    @Schema(description = "城市代码(adcode)")
    private String cityAdcode;

    @Schema(description = "区县代码(adcode)")
    private String districtAdcode;

    @Schema(description = "用户经度", required = true)
    private BigDecimal longitude;

    @Schema(description = "用户纬度", required = true)
    private BigDecimal latitude;

    @Schema(description = "搜索半径(公里)，默认5公里")
    private Double radius = 5.0;

    @Schema(description = "返回数量，默认10条")
    private Integer limit = 10;
}
