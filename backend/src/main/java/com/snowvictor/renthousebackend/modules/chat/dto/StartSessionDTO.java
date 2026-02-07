package com.snowvictor.renthousebackend.modules.chat.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StartSessionDTO {

    @NotNull(message = "houseId不能为空")
    private Long houseId;
}
