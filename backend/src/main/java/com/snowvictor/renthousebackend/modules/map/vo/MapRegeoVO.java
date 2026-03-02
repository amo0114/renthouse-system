package com.snowvictor.renthousebackend.modules.map.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "逆地理编码结果")
public class MapRegeoVO {

    @Schema(description = "城市")
    private String city;

    @Schema(description = "行政区")
    private String district;

    @Schema(description = "adcode")
    private String adcode;

    @Schema(description = "POI名称")
    private String poiName;

    @Schema(description = "格式化地址")
    private String formattedAddress;

    @Schema(description = "经度")
    private BigDecimal lng;

    @Schema(description = "纬度")
    private BigDecimal lat;
}
