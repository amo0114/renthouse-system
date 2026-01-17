package com.snowvictor.renthousebackend.modules.house.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收藏房源列表 VO
 * 专用于我的收藏分页查询，包含收藏相关的特有字段
 *
 * @Author: MoYuan
 * @Date: 2026/1/16
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "收藏房源列表 VO")
public class FavoriteHouseVO {

    // ==================== 房源基本信息 ====================

    @Schema(description = "房源ID")
    private Long id;

    @Schema(description = "房源标题")
    private String title;

    @Schema(description = "省份")
    private String province;

    @Schema(description = "城市")
    private String city;

    @Schema(description = "区/县")
    private String district;

    @Schema(description = "详细地址")
    private String address;

    @Schema(description = "面积(平米)")
    private BigDecimal area;

    @Schema(description = "月租金(元)")
    private BigDecimal rent;

    @Schema(description = "封面图URL")
    private String coverUrl;

    @Schema(description = "室")
    private Integer roomNum;

    @Schema(description = "厅")
    private Integer hallNum;

    @Schema(description = "卫")
    private Integer toiletNum;

    // ==================== 收藏特有字段 ====================

    @Schema(description = "收藏时间")
    private LocalDateTime collectedTime;

    // ==================== 房源状态字段 ====================

    @Schema(description = "房源状态: 0-审核中 1-已发布 2-已租出 3-已下架")
    private Byte status;

    @Schema(description = "房源状态描述")
    private String statusDesc;

    @Schema(description = "是否可用(已发布状态)")
    private Boolean available;

    @Schema(description = "下架/审核拒绝原因(仅下架或审核中状态有值)")
    private String unavailableReason;

    // ==================== 房东信息 ====================

    @Schema(description = "房东姓名")
    private String landlordName;
}
