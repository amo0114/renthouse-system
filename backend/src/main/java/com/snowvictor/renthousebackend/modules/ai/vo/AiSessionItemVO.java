package com.snowvictor.renthousebackend.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiSessionItemVO {

    private String sessionId;
    private String title;
    private String lastPreview;
    private Long lastActiveAt;
    private Long msgCount;
}
