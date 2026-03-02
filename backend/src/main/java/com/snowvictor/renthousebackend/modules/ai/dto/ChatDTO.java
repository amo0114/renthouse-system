package com.snowvictor.renthousebackend.modules.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatDTO {

    /**
     * 用户的问题
     */
    @NotBlank(message = "question不能为空")
    private String question;
    /**
     * 会话id
     */
    @NotBlank(message = "sessionId不能为空")
    private String sessionId;
}
