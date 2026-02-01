package com.snowvictor.renthousebackend.modules.house.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 浏览历史 VO
 *
 * @author MoYuan
 * @since 2025-01-28
 */
@Data
@Schema(description = "浏览历史展示对象")
public class BrowsingHistoryVO {

    @Schema(description = "房源ID")
    private Long houseId;

    @Schema(description = "房源标题")
    private String title;

    @Schema(description = "封面图URL")
    private String coverUrl;

    @Schema(description = "月租金")
    private BigDecimal rent;

    @Schema(description = "省份")
    private String province;

    @Schema(description = "城市")
    private String city;

    @Schema(description = "区/县")
    private String district;

    @Schema(description = "详细地址")
    private String address;

    @Schema(description = "室")
    private Integer roomNum;

    @Schema(description = "厅")
    private Integer hallNum;

    @Schema(description = "卫")
    private Integer toiletNum;

    @Schema(description = "面积")
    private BigDecimal area;

    @Schema(description = "房源状态: 1-已发布 0-审核中/下架等")
    private Byte status;
    
    @Schema(description = "房源状态描述")
    private String statusDesc;

    @Schema(description = "最近浏览时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime browseTime;
}
