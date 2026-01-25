package com.snowvictor.renthousebackend.modules.system.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.snowvictor.renthousebackend.common.entity.PageQuery;

/**
 * 字典分页查询 DTO
 *
 * @author MoYuan
 * @since 2026-01-05
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "字典分页查询参数")
public class SysDictQueryDTO extends PageQuery {

    @Schema(description = "父级ID (查一级字典传0)", example = "0")
    private Long parentId;

    @Schema(description = "关键词 (编码或名称)", example = "status")
    private String keyword;

    @Schema(description = "状态: 0-禁用 1-启用")
    private Byte status;
}
