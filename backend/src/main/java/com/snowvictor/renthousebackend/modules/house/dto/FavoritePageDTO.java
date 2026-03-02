package com.snowvictor.renthousebackend.modules.house.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 我的收藏分页查询 DTO
 *
 * @Author: MoYuan
 */
@Data
@Schema(description = "我的收藏分页查询")
public class FavoritePageDTO {

    @Min(value = 1, message = "页码最小为1")
    @Schema(description = "当前页码", example = "1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页条数最小为1")
    @Max(value = 50, message = "每页条数最大为50")
    @Schema(description = "每页条数", example = "10")
    private Long pageSize = 10L;

    @Schema(description = "关键词搜索(标题/地址)")
    private String keyword;

    @Schema(description = "房源状态筛选: null-全部, 1-可用(已发布), 0-不可用(非发布状态)")
    private Integer availableStatus;
}
