package com.snowvictor.renthousebackend.modules.chat.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DeleteSessionDTO {
    @NotNull(message = "sessionId不能为空")
    private Long sessionId;
}
