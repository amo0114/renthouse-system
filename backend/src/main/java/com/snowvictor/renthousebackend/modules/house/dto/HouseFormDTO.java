package com.snowvictor.renthousebackend.modules.house.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.snowvictor.renthousebackend.common.validation.CreateGroup;
import com.snowvictor.renthousebackend.common.validation.UpdateGroup;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Schema(description = "房东房源表单（发布/编辑通用）")
public class HouseFormDTO {

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "房源标题不能为空")
    @Size(max = 100, message = "房源标题长度不能超过100字符")
    private String title;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "省份不能为空")
    private String province;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "城市不能为空")
    private String city;

    @Schema(description = "城市代码(adcode)")
    private String cityAdcode;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "区县不能为空")
    private String district;

    @Schema(description = "区县代码(adcode)")
    private String districtAdcode;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "详细地址不能为空")
    @Size(max = 200, message = "地址长度不能超过200字符")
    private String address;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "租金不能为空")
    @DecimalMin(value = "0.01", message = "租金必须大于0")
    private BigDecimal rent;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "押金不能为空")
    @DecimalMin(value = "0.00", message = "押金不能为负数")
    private BigDecimal deposit;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "付款方式不能为空")
    @Pattern(regexp = "^y\\d+f\\d+$", message = "付款方式格式不正确，示例：y1f3")
    private String payMethod;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "租赁类型不能为空")
    @Min(value = 1) @Max(value = 2)
    private Byte rentType;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "房屋类型不能为空")
    @Min(value = 1) @Max(value = 3)
    private Byte houseType;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "面积不能为空")
    @DecimalMin(value = "1.00", message = "面积必须大于0")
    private BigDecimal area;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "室数量不能为空")
    @Min(value = 1)
    private Integer roomNum;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "厅数量不能为空")
    @Min(value = 0)
    private Integer hallNum;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "卫数量不能为空")
    @Min(value = 0)
    private Integer toiletNum;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "所在楼层不能为空")
    @Min(value = 1)
    private Integer floor;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "总楼层不能为空")
    @Min(value = 1)
    private Integer totalFloor;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "朝向不能为空")
    private String orientation;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "装修情况不能为空")
    private String decoration;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "建造年份不能为空")
    @Min(1900) @Max(2100)
    private Integer buildYear;

    @NotEmpty(groups = {CreateGroup.class, UpdateGroup.class}, message = "配套设施不能为空")
    private List<String> facilities;

    @Size(max = 2000, message = "房源描述不能超过2000字符")
    private String description;

    @NotBlank(groups = {CreateGroup.class, UpdateGroup.class}, message = "封面图不能为空")
    private String coverUrl;

    @NotEmpty(groups = {CreateGroup.class, UpdateGroup.class}, message = "至少上传一张房源图片")
    private List<String> imageUrls;

    @Schema(description = "房源图片ID列表")
    private List<String> imageIds;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "可入住日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkInTime;

    @NotNull(groups = {CreateGroup.class, UpdateGroup.class}, message = "最短租期不能为空")
    @Min(value = 1, message = "最短租期至少为1个月")
    private Integer minLease;
}
