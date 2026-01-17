package com.snowvictor.renthousebackend.modules.house.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 房源分页查询条件
 * @Author: MoYuan
 * @Date: 2026/1/4
 * @Description: TODO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "房源列表分页查询条件")
public class HousePageQueryDTO extends PageQuery {
    @Schema(description = "关键词（房源标题/地址）")
    private String keyword;

    @Schema(description = "状态: 0-禁用 1-正常")
    private Integer status;
}
