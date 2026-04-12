package com.snowvictor.renthousebackend.modules.ai.tools.request;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * 房源详情 Tool 入参
 */
public record HouseDetailRequest(
        @JsonPropertyDescription("房源ID") Long houseId
) {}
