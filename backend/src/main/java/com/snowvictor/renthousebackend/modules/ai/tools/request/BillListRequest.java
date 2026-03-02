package com.snowvictor.renthousebackend.modules.ai.tools.request;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * 查询账单列表 Tool 入参
 */
public record BillListRequest(
        @JsonPropertyDescription("账单状态，可选：0-待支付 1-已支付 2-已逾期 3-已作废 4-已退还") Integer status,
        @JsonPropertyDescription("合同ID，可选，用于按合同筛选") Long agreementId,
        @JsonPropertyDescription("房源ID，可选；当 agreementId 为空时生效") Long houseId,
        @JsonPropertyDescription("页码，从1开始，可选，默认1") Integer pageNo,
        @JsonPropertyDescription("每页条数，可选，默认5，最大10") Integer pageSize
) {
}
