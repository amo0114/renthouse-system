package com.snowvictor.renthousebackend.modules.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * AI 流式事件（v2 协议）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiStreamEventDTO {

    private String version;
    private String event;
    private String messageId;
    private String partId;
    private String role;
    private String partType;
    private Long seq;
    private Map<String, Object> payload;
    private Long ts;
}
