package com.snowvictor.renthousebackend.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiSessionTitleDTO {

    @NotBlank(message = "sessionId不能为空")
    private String sessionId;

    @NotBlank(message = "title不能为空")
    @Size(max = 50, message = "title最长50个字符")
    private String title;
}
