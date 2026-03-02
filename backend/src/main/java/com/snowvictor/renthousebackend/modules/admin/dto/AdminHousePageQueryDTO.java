package com.snowvictor.renthousebackend.modules.admin.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端房源分页查询条件
 *
 * @author MoYuan
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理端房源分页查询条件")
public class AdminHousePageQueryDTO extends PageQuery {

    @Schema(description = "关键词（房源标题/地址）")
    private String keyword;

    @Schema(description = "状态: 0-审核中 1-已发布 2-已租出 3-已下架")
    private Integer status;

    @Schema(description = "房东ID")
    private Long landlordId;
}
