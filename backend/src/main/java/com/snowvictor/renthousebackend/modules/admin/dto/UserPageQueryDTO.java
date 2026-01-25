package com.snowvictor.renthousebackend.modules.admin.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户分页查询条件
 *
 * @author MoYuan
 * @since 2025-12-28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "用户分页查询条件")
public class UserPageQueryDTO extends PageQuery {

    @Schema(description = "关键词（用户名/手机号）")
    private String keyword;

    @Schema(description = "角色: 1-管理员 2-房东 3-租客")
    private Integer role;

    @Schema(description = "状态: 0-禁用 1-正常")
    private Integer status;
}