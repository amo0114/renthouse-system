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

    /** 消息唯一标识 */
    private String id;

    /** 角色: user / assistant / system */
    private String role;

    /** 消息内容 */
    private String content;

    /** 消息时间戳 */
    private Long createdAt;

    /** 结构化卡片数据（如房源卡片），仅 AI 消息携带 tool 结果时有值 */
    private List<Map<String, Object>> cards;
}
