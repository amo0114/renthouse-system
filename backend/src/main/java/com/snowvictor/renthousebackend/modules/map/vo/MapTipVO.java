package com.snowvictor.renthousebackend.modules.map.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "输入提示")
public class MapTipVO {

    @Schema(description = "POI 名称")
    private String name;

    @Schema(description = "地址")
    private String address;

    @Schema(description = "城市")
    private String city;

    @Schema(description = "行政区")
    private String district;

    @Schema(description = "adcode")
    private String adcode;

    @Schema(description = "typecode")
    private String typecode;

    @Schema(description = "经度")
    private BigDecimal lng;

    @Schema(description = "纬度")
    private BigDecimal lat;
}
