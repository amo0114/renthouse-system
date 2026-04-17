package com.snowvictor.renthousebackend.modules.ai.config;

import com.snowvictor.renthousebackend.modules.ai.memory.RedisChatMemory;
import com.snowvictor.renthousebackend.modules.ai.moderation.ContentModerationService;
import com.snowvictor.renthousebackend.modules.ai.moderation.ModerationAdvisor;
import com.snowvictor.renthousebackend.modules.ai.moderation.ModerationAuditService;
import com.snowvictor.renthousebackend.modules.ai.observability.AiMetrics;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @Author: MoYuan
 * @Date: 2026/2/25
 * @Description: AI模块配置类
 */
@Configuration
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiConfig {

    @Bean
    public ChatClient chatClient(ChatModel chatModel,
                                 SimpleLoggerAdvisor simpleLoggerAdvisor,
                                 MessageChatMemoryAdvisor messageChatMemoryAdvisor,
                                 ModerationAdvisor moderationAdvisor) {
        // System Prompt 由 Service 层按用户角色动态设定，不在此处硬编码
        // Advisor 顺序：logger → moderation（memory 之前，避免拦截内容入历史）→ memory
        return ChatClient.builder(chatModel)
                .defaultAdvisors(simpleLoggerAdvisor, moderationAdvisor, messageChatMemoryAdvisor)
                .build();
    }

    @Bean
    public SimpleLoggerAdvisor simpleLoggerAdvisor() {
        return new SimpleLoggerAdvisor();
    }

    /**
     * ChatMemory Bean — 由 RedisChatMemory（@Component）自动注入
     * 这里直接透传，让 Spring 容器管理生命周期
     */
    @Bean
    public ChatMemory chatMemory(RedisChatMemory redisChatMemory) {
        return redisChatMemory;
    }

    @Bean
    public MessageChatMemoryAdvisor messageChatMemoryAdvisor(ChatMemory chatMemory) {
        return MessageChatMemoryAdvisor.builder(chatMemory).build();
    }

    @Bean
    public ModerationAdvisor moderationAdvisor(ContentModerationService moderationService,
                                               ModerationAuditService auditService,
                                               AiMetrics aiMetrics) {
        return new ModerationAdvisor(moderationService, auditService, aiMetrics);
    }
}
