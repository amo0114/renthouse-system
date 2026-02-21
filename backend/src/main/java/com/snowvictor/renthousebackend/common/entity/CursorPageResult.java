package com.snowvictor.renthousebackend.common.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "游标分页返回")
public class CursorPageResult<T> {

    @Schema(description = "数据列表")
    private List<T> list;

    @Schema(description = "是否还有下一页")
    private Boolean hasMore;

    @Schema(description = "下一页游标时间")
    private LocalDateTime nextCursorTime;

    @Schema(description = "下一页游标ID")
    private Long nextCursorId;
}