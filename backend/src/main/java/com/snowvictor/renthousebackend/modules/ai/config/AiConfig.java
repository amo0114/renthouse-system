package com.snowvictor.renthousebackend.modules.ai.config;

import com.snowvictor.renthousebackend.modules.ai.memory.RedisChatMemory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
                                 SafeGuardAdvisor safeGuardAdvisor) {
        // System Prompt 由 Service 层按用户角色动态设定，不在此处硬编码
        return ChatClient.builder(chatModel)
                .defaultAdvisors(simpleLoggerAdvisor, messageChatMemoryAdvisor, safeGuardAdvisor)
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
    public SafeGuardAdvisor safeGuardAdvisor() {
        List<String> sensitiveWords = List.of("敏感词1", "敏感词2");
        return new SafeGuardAdvisor(
                sensitiveWords,
                "敏感词提示：请勿输入敏感词！",
                Advisor.DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER
        );
    }

    /**
     * AI 流式任务执行器：每个任务一个虚拟线程
     * <p>SSE 端点用，承载 LLM 流消费 + 事件分发 + 边缘异步任务（如卡片持久化）</p>
     * <p>
     * 任务级超时由 SseEmitter 在 HTTP 层把控（见
     * {@link com.snowvictor.renthousebackend.modules.ai.service.impl.AiChatServiceImpl#chatStreamV2});
     * 这里的虚拟线程本身不做内部超时——上游 LLM 流卡死时，
     * 应用关闭时（{@code destroyMethod="close"}）会等待 in-flight 任务自然结束，可能短暂延迟容器关闭。
     * </p>
     */
    @Bean(name = "aiTaskExecutor", destroyMethod = "close")
    public ExecutorService aiTaskExecutor() {
        return Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("ai-task-", 0).factory()
        );
    }
}
