package com.snowvictor.renthousebackend.modules.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiMessagePersistDTO implements Serializable {
    private Long userId;
    private String sessionId;      // 不含 userId 前缀
    private String messageUid;     // 幂等键，生产端生成 UUID
    private String role;           // USER / ASSISTANT / SYSTEM
    private String contentType;    // text（默认）
    private String content;
    private Integer tokensUsed;    // assistant 时可填，一期可为 null
    private String modelName;      // 一期可为 null
    private String requestId;      // 一期可为 null
    private String finishReason;   // 一期可为 null
}