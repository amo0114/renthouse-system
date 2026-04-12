package com.snowvictor.renthousebackend.modules.house.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 房东发布房源请求 DTO
 * @author MoYuan
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "房东发布房源请求参数")
public class HousePublishDTO {

    @Schema(description = "房源标题", example = "豪华三居室近地铁")
    @NotBlank(message = "房源标题不能为空")
    @Size(max = 100, message = "房源标题长度不能超过100字符")
    private String title;


    @Schema(description = "省份", example = "北京市")
    @NotBlank(message = "省份不能为空")
    private String province;


    @Schema(description = "城市", example = "北京市")
    @NotBlank(message = "城市不能为空")
    private String city;

    @Schema(description = "城市代码(adcode)", example = "110000")
    private String cityAdcode;


    @Schema(description = "区县", example = "东城区")
    @NotBlank(message = "区县不能为空")
    private String district;

    @Schema(description = "区县代码(adcode)", example = "110101")
    private String districtAdcode;


    @Schema(description = "详细地址", example = "哈哈小区 某某街道88号")
    @NotBlank(message = "详细地址不能为空")
    @Size(max = 200, message = "地址长度不能超过200字符")
    private String address;


    @Schema(description = "月租金（元）", example = "4000")
    @NotNull(message = "租金不能为空")
    @DecimalMin(value = "0.01", message = "租金必须大于0")
    private BigDecimal rent;


    @Schema(description = "押金（元）", example = "3000")
    @NotNull(message = "押金不能为空")
    @DecimalMin(value = "0.00", message = "押金不能为负数")
    private BigDecimal deposit;


    @Schema(description = "付款方式编码", example = "yy1f1")
    @NotBlank(message = "付款方式不能为空")
    private String payMethod;


    @Schema(description = "租赁类型（1整租 2合租）", example = "1")
    @NotNull(message = "租赁类型不能为空")
    @Min(value = 1, message = "租赁类型不合法")
    @Max(value = 2, message = "租赁类型不合法")
    private Byte rentType;


    @Schema(description = "房屋类型（1住宅 2公寓 3别墅）", example = "3")
    @NotNull(message = "房屋类型不能为空")
    @Min(value = 1, message = "房屋类型不合法")
    @Max(value = 3, message = "房屋类型不合法")
    private Byte houseType;


    @Schema(description = "面积（平米）", example = "100")
    @NotNull(message = "面积不能为空")
    @DecimalMin(value = "1.00", message = "面积必须大于0")
    private BigDecimal area;


    @Schema(description = "室数量", example = "3")
    @NotNull(message = "室数量不能为空")
    @Min(value = 1, message = "室数量至少为1")
    private Integer roomNum;


    @Schema(description = "厅数量", example = "1")
    @NotNull(message = "厅数量不能为空")
    @Min(value = 0, message = "厅数量不能为负数")
    private Integer hallNum;


    @Schema(description = "卫数量", example = "1")
    @NotNull(message = "卫数量不能为空")
    @Min(value = 0, message = "卫数量不能为负数")
    private Integer toiletNum;


    @Schema(description = "所在楼层", example = "11")
    @NotNull(message = "所在楼层不能为空")
    @Min(value = 1, message = "楼层必须大于0")
    private Integer floor;


    @Schema(description = "总楼层", example = "17")
    @NotNull(message = "总楼层不能为空")
    @Min(value = 1, message = "总楼层必须大于0")
    private Integer totalFloor;


    @Schema(description = "朝向编码", example = "west_south")
    @NotBlank(message = "朝向不能为空")
    private String orientation;


    @Schema(description = "装修情况编码", example = "superluxury")
    @NotBlank(message = "装修情况不能为空")
    private String decoration;


    @Schema(description = "建造年份", example = "2022")
    @NotNull(message = "建造年份不能为空")
    @Min(value = 1900, message = "建造年份不合法")
    @Max(value = 2100, message = "建造年份不合法")
    private Integer buildYear;


    @Schema(description = "配套设施列表", example = "[\"tv\",\"washer\",\"air_conditioner\"]")
    @NotEmpty(message = "配套设施不能为空")
    private List<String> facilities;


    @Schema(description = "房源描述", example = "很豪华很豪华很豪华")
    @Size(max = 2000, message = "房源描述不能超过2000字符")
    private String description;


    @Schema(description = "封面图片URL", example = "upload/house/image/xxx.jpg")
    @NotBlank(message = "封面图不能为空")
    private String coverUrl;


    @Schema(description = "房源图片列表", example = "[\"upload/house/image/1.jpg\",\"upload/house/image/2.jpg\"]")
    @NotEmpty(message = "至少上传一张房源图片")
    private List<String> imageUrls;

    @Schema(description = "房源图片ID列表", example = "[\"123456789\",\"987654321\"]")
    private List<String> imageIds;

    @Schema(description = "可入住日期", example = "2026-01-24")
    @NotNull(message = "可入住日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkInTime;


    @Schema(description = "最短租期（月）", example = "12")
    @NotNull(message = "最短租期不能为空")
    @Min(value = 1, message = "最短租期至少为1个月")
    private Integer minLease;
}
