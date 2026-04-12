package com.snowvictor.renthousebackend.modules.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiSessionUpsertDTO implements Serializable {
    private Long userId;
    private String sessionId;
    private String title;
    private String lastPreview;
    private Integer msgCount;
    private LocalDateTime lastActiveAt;
    private Boolean deleted;       // false=正常, true=软删
}