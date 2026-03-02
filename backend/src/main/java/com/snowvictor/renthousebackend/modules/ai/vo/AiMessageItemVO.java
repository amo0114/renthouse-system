package com.snowvictor.renthousebackend.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiMessageItemVO {

    private String role;
    private String content;

    /** 结构化卡片数据（如房源卡片），仅 AI 消息携带 tool 结果时有值 */
    private List<Map<String, Object>> cards;
}
