package com.snowvictor.renthousebackend.modules.system.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 操作日志分页查询条件
 *
 * @author MoYuan
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "操作日志分页查询条件")
public class SysLogQueryDTO extends PageQuery {

    @Schema(description = "操作人账号")
    private String username;

    @Schema(description = "操作模块")
    private String module;

    @Schema(description = "状态: 0-失败 1-成功")
    private Integer status;

    @Schema(description = "开始时间 yyyy-MM-dd")
    private String startTime;

    @Schema(description = "结束时间 yyyy-MM-dd")
    private String endTime;
}
