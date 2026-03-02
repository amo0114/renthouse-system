package com.snowvictor.renthousebackend.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiMessagePageVO {

    private List<AiMessageItemVO> list;
    private Boolean hasMore;
}
