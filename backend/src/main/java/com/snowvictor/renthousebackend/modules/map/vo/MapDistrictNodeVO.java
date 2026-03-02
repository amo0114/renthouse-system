package com.snowvictor.renthousebackend.modules.map.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "行政区节点")
public class MapDistrictNodeVO {

    @Schema(description = "名称")
    private String name;

    @Schema(description = "adcode")
    private String adcode;

    @Schema(description = "citycode")
    private String citycode;

    @Schema(description = "中心点经度")
    private BigDecimal lng;

    @Schema(description = "中心点纬度")
    private BigDecimal lat;

    @Schema(description = "子区域")
    private List<MapDistrictNodeVO> children = new ArrayList<>();
}
