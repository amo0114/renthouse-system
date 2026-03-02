package com.snowvictor.renthousebackend.modules.map.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 地理编码结果 VO（地址转经纬度和 adcode）
 *
 * @author MoYuan
 * @date 2026/02/21
 */
@Data
@Schema(description = "地理编码结果")
public class MapGeocodeVO {

    @Schema(description = "经度")
    private BigDecimal lng;

    @Schema(description = "纬度")
    private BigDecimal lat;

    @Schema(description = "城市代码(adcode)")
    private String cityAdcode;

    @Schema(description = "区县代码(adcode)")
    private String districtAdcode;

    @Schema(description = "格式化地址")
    private String formattedAddress;
}
