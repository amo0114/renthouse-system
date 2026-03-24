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
 * @Date: 2026/1/5
 * @Description: 房源详情 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "房源详情 VO")
public class HouseDetailVO {

    @Schema(description = "房源ID")
    private Long id;

    @Schema(description = "房源标题")
    private String title;

    @Schema(description = "省份")
    private String province;

    @Schema(description = "城市")
    private String city;

    @Schema(description = "城市代码(adcode)")
    private String cityAdcode;

    @Schema(description = "区/县")
    private String district;

    @Schema(description = "区县代码(adcode)")
    private String districtAdcode;

    @Schema(description = "详细地址")
    private String address;

    @Schema(description = "最近地铁站")
    private String subwayStation;

    @Schema(description = "地铁距离(米)")
    private Integer subwayDistance;

    @Schema(description = "经度")
    private BigDecimal longitude;

    @Schema(description = "纬度")
    private BigDecimal latitude;

    @Schema(description = "月租金(元)")
    private BigDecimal monthlyRent;

    @Schema(description = "押金(元)")
    private BigDecimal deposit;

    @Schema(description = "付款方式value")
    private String payMethod;

    @Schema(description = "付款方式label(中文)")
    private String payMethodLabel;

    @Schema(description = "租赁类型: 1-整租 2-合租")
    private Byte rentType;

    @Schema(description = "租赁类型label(中文)")
    private String rentTypeLabel;

    @Schema(description = "房屋类型: 1-住宅 2-公寓 3-别墅")
    private Byte houseType;

    @Schema(description = "房屋类型label(中文)")
    private String houseTypeLabel;

    @Schema(description = "面积(平米)")
    private BigDecimal area;

    @Schema(description = "室")
    private Integer roomNum;

    @Schema(description = "厅")
    private Integer hallNum;

    @Schema(description = "卫")
    private Integer toiletNum;

    @Schema(description = "所在楼层")
    private Integer floor;

    @Schema(description = "总楼层")
    private Integer totalFloor;

    @Schema(description = "户型字符串", example = "1室1厅1卫")
    public String getRoomTypeStr() {
        int room = roomNum == null ? 0 : roomNum;
        int hall = hallNum == null ? 0 : hallNum;
        int toilet = toiletNum == null ? 0 : toiletNum;
        return room + "室" + hall + "厅" + toilet + "卫";
    }

    @Schema(description = "楼层字符串", example = "8/20层")
    public String getFloorStr() {
        if (floor == null || totalFloor == null) {
            return null;
        }
        return floor + "/" + totalFloor + "层";
    }

    @Schema(description = "朝向value")
    private String orientation;

    @Schema(description = "朝向label(中文)")
    private String orientationLabel;

    @Schema(description = "装修情况value")
    private String decoration;

    @Schema(description = "装修情况label(中文)")
    private String decorationLabel;

    @Schema(description = "建造年份")
    private Integer buildYear;

    @Schema(description = "配套设施列表(中文)")
    private List<String> facilities;

    @Schema(description = "房源特色标签（基于设施和属性生成）")
    private List<String> tags;

    @Schema(description = "房源描述")
    private String description;

    @Schema(description = "封面图URL")
    private String coverUrl;

    @Schema(description = "可入住时间")
    private String checkInTime;

    @Schema(description = "最短租期(月)")
    private Integer minLease;

    @Schema(description = "浏览次数")
    private Integer viewCount;

    @Schema(description = "收藏次数")
    private Integer collectCount;

    @Schema(description = "状态: 0-审核中 1-已发布 2-已租出 3-已下架")
    private Byte status;

    @Schema(description = "审核备注(审核拒绝时的原因)")
    private String auditRemark;

    @Schema(description = "下架原因(管理员下架时的原因)")
    private String offlineReason;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "房东ID")
    private Long landlordId;

    @Schema(description = "房东信息")
    private LandlordInfo landlord;

    @Schema(description = "房源图片列表")
    private List<String> images;

    @Schema(description = "房源图片ID列表")
    private List<String> imageIds;

    @Data
    @Schema(description = "房东信息")
    public static class LandlordInfo {
        @Schema(description = "房东姓名")
        private String name;

        @Schema(description = "房东手机号")
        private String mobile;

        @Schema(description = "房东头像")
        private String avatar;
    }
}
