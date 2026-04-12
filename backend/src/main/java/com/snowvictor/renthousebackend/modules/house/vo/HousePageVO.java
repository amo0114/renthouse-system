package com.snowvictor.renthousebackend.modules.house.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @Author: MoYuan
 * @Date: 2026/1/4
 * @Description: 房源列表分页 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "房源列表分页 VO")
public class HousePageVO {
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

    @Schema(description = "状态: 0-审核中 1-已发布 2-已租出 3-已下架")
    private Byte status;

    @Schema(description = "审核备注(审核拒绝时的原因)")
    private String auditRemark;

    @Schema(description = "下架原因(管理员下架时的原因)")
    private String offlineReason;

    @Schema(description = "浏览次数")
    private Integer viewCount;

    @Schema(description = "收藏次数")
    private Integer collectCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "封面图URL")
    private String coverUrl;

    @Schema(description = "室")
    private Integer roomNum;

    @Schema(description = "厅")
    private Integer hallNum;

    @Schema(description = "卫")
    private Integer toiletNum;

    @Schema(description = "房东姓名")
    private String landlordName;

    // ========== 扩展字段 ==========

    @Schema(description = "所在楼层")
    private Integer floor;

    @Schema(description = "总楼层")
    private Integer totalFloor;

    @Schema(description = "朝向")
    private String orientation;

    @Schema(description = "装修情况")
    private String decoration;

    @Schema(description = "配套设施列表")
    private List<String> facilities;

    @Schema(description = "房源特色标签（基于设施和属性生成）")
    private List<String> tags;

    @Schema(description = "距离用户位置的距离(公里)，仅附近查询返回")
    private Double distance;
}
