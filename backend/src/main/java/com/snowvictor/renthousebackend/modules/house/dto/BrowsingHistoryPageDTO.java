package com.snowvictor.renthousebackend.modules.house.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 浏览历史分页查询 DTO
 *
 * @author MoYuan
 * @since 2025-01-28
 */
@Data
@Schema(description = "浏览历史分页查询参数")
public class BrowsingHistoryPageDTO {

    @Min(value = 1, message = "页码最小为1")
    @Schema(description = "当前页码", example = "1", defaultValue = "1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页条数最小为1")
    @Max(value = 50, message = "每页条数最大为50")
    @Schema(description = "每页条数", example = "10", defaultValue = "10")
    private Long pageSize = 10L;
}
