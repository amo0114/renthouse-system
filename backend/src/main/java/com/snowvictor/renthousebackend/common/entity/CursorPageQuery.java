package com.snowvictor.renthousebackend.common.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @Author: MoYuan
 * @Date: 2026/2/20
 * @Description: 游标分页
 */
@Data
@Schema(description = "分页查询基类（游标分页）")
public class CursorPageQuery {
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    @Schema(description = "游标时间：上一页最后一条的createTime（第一页不传）")
    private LocalDateTime cursorTime;

    @Schema(description = "游标ID：上一页最后一条的id（第一页不传）")
    private Long cursorId;

    @Schema(description = "每页条数，最大100", example = "10")
    private Integer pageSize;

    public Integer getPageSize() {
        int size = (pageSize == null || pageSize < 1) ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }
}