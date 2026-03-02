package com.snowvictor.renthousebackend.modules.house.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;

import java.math.BigDecimal;
import java.util.List;

/**
 * <p>
 * 房源信息表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@TableName(value = "house", autoResultMap = true)
@Accessors(chain = true)
public class House extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 房东ID
     */
    @TableField("landlord_id")
    private Long landlordId;

    /**
     * 房源标题
     */
    @TableField("title")
    private String title;

    /**
     * 省
     */
    @TableField("province")
    private String province;

    /**
     * 市
     */
    @TableField("city")
    private String city;

    /**
     * 城市代码(adcode)
     */
    @TableField("city_adcode")
    private String cityAdcode;

    /**
     * 区/县
     */
    @TableField("district")
    private String district;

    /**
     * 区县代码(adcode)
     */
    @TableField("district_adcode")
    private String districtAdcode;

    /**
     * 详细地址
     */
    @TableField("address")
    private String address;

    /**
     * 经度
     */
    @TableField("longitude")
    private BigDecimal longitude;

    /**
     * 纬度
     */
    @TableField("latitude")
    private BigDecimal latitude;

    /**
     * 月租金(元)
     */
    @TableField("rent")
    private BigDecimal rent;

    /**
     * 押金(元)
     */
    @TableField("deposit")
    private BigDecimal deposit;

    /**
     * 付款方式
     */
    @TableField("pay_method")
    private String payMethod;

    /**
     * 租赁类型: 1-整租 2-合租
     */
    @TableField("rent_type")
    private Byte rentType;

    /**
     * 房屋类型: 1-住宅 2-公寓 3-别墅
     */
    @TableField("house_type")
    private Byte houseType;

    /**
     * 面积(平米)
     */
    @TableField("area")
    private BigDecimal area;

    /**
     * 室
     */
    @TableField("room_num")
    private Integer roomNum;

    /**
     * 厅
     */
    @TableField("hall_num")
    private Integer hallNum;

    /**
     * 卫
     */
    @TableField("toilet_num")
    private Integer toiletNum;

    /**
     * 所在楼层
     */
    @TableField("floor")
    private Integer floor;

    /**
     * 总楼层
     */
    @TableField("total_floor")
    private Integer totalFloor;

    /**
     * 朝向
     */
    @TableField("orientation")
    private String orientation;

    /**
     * 装修情况
     */
    @TableField("decoration")
    private String decoration;

    /**
     * 建造年份
     */
    @TableField("build_year")
    private Integer buildYear;

    /**
     * 配套设施(JSON数组)
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> facilities;

    /**
     * 房源描述
     */
    @TableField("description")
    private String description;

    /**
     * 封面图URL
     */
    @TableField("cover_url")
    private String coverUrl;

    /**
     * 可入住时间
     */
    @TableField("check_in_time")
    private String checkInTime;

    /**
     * 最短租期(月)
     */
    @TableField("min_lease")
    private Integer minLease;

    /**
     * 浏览次数
     */
    @TableField("view_count")
    private Integer viewCount;

    /**
     * 收藏次数
     */
    @TableField("collect_count")
    private Integer collectCount;

    /**
     * 状态: 0-审核中 1-已发布 2-已租出 3-已下架
     */
    @TableField("status")
    private HouseStatusEnum status;

    /**
     * 审核备注
     */
    @TableField("audit_remark")
    private String auditRemark;

    /**
     * 下架原因
     */
    @TableField("offline_reason")
    private String offlineReason;
}
