package com.snowvictor.renthousebackend.modules.house.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * H5首页统计数据 VO
 */
@Data
@Schema(description = "H5首页统计数据")
public class HomeStatsVO {

    @Schema(description = "房源数量", example = "50000")
    private Long houseCount;

    @Schema(description = "房源数量显示文本", example = "50000+")
    private String houseCountText;

    @Schema(description = "好评率显示文本", example = "98%")
    private String goodRateText;

    @Schema(description = "平均响应时间显示文本", example = "2小时")
    private String avgResponseText;

    @Schema(description = "热门商圈列表")
    private List<HotAreaVO> hotAreas;

    @Data
    @Schema(description = "热门商圈")
    public static class HotAreaVO {
        @Schema(description = "商圈名称", example = "望京")
        private String name;

        @Schema(description = "房源数量", example = "2341")
        private Integer count;
    }
}
