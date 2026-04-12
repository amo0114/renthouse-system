package com.snowvictor.renthousebackend.modules.ai.tools.request;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * 查询预约列表 Tool 入参
 */
public record AppointmentListRequest(
        @JsonPropertyDescription("预约状态，可选：0-待确认 1-已确认 2-已取消 3-已完成 4-已爽约") Integer status,
        @JsonPropertyDescription("页码，从1开始，可选，默认1") Integer pageNo,
        @JsonPropertyDescription("每页条数，可选，默认5，最大10") Integer pageSize
) {
}
