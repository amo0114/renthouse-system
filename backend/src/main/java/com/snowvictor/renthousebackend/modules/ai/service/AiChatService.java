package com.snowvictor.renthousebackend.modules.ai.service;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import reactor.core.publisher.Flux;

/**
 * @Author: MoYuan
 * @Date: 2026/2/25
 * @Description: AI 对话服务
 */
public interface AiChatService {

    /**
     * 普通对话（同步）
     *
     * @param question  用户提问
     * @param sessionId 会话id
     * @param userId    当前用户ID
     * @param role      当前用户角色
     * @return 大模型的回答
     */
    String chat(String question, String sessionId, Long userId, UserRoleEnum role);

    /**
     * 流式对话（SSE）
     *
     * @param question  用户问题
     * @param sessionId 会话id
     * @param userId    当前用户ID
     * @param role      当前用户角色
     * @return LLM 流式回答
     */
    Flux<String> chatStream(String question, String sessionId, Long userId, UserRoleEnum role);

    /**
     * 流式对话（v2 事件协议）
     *
     * @param question  用户问题
     * @param sessionId 会话id
     * @param userId    当前用户ID
     * @param role      当前用户角色
     * @return SSE data 内容（每条为 JSON 事件字符串）
     */
    Flux<String> chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role);
}
