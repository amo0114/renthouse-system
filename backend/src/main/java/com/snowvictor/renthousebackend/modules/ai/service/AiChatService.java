package com.snowvictor.renthousebackend.modules.ai.service;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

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
     * SSE 流式对话（v2 单一事件协议：text / card / error / done）
     *
     * @param question  用户问题
     * @param sessionId 会话id
     * @param userId    当前用户ID
     * @param role      当前用户角色
     * @return SseEmitter，由 Service 内部用虚拟线程消费 LLM 流并写入事件
     */
    SseEmitter chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role);
}
