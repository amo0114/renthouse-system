package com.snowvictor.renthousebackend.modules.ai.service.impl;

import cn.hutool.core.date.DateUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.memory.RedisChatMemory;
import com.snowvictor.renthousebackend.modules.ai.prompt.PromptAssembler;
import com.snowvictor.renthousebackend.modules.ai.service.AiChatService;
import com.snowvictor.renthousebackend.modules.ai.service.AiSessionService;
import com.snowvictor.renthousebackend.modules.ai.stream.SseEventSender;
import com.snowvictor.renthousebackend.modules.ai.tools.AiToolProvider;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadLocalRandom;

/**
 * AI 对话服务实现（Spring AI Advisor + Tool Calling + 虚拟线程 SSE）
 * <p>
 * chat()        — 同步对话，沿用原有 ChatClient.call() 路径
 * chatStreamV2() — SSE：Servlet 线程返回 SseEmitter，虚拟线程消费 LLM 流并发事件
 * </p>
 * <p>
 * 鉴权由 SaInterceptorAsyncGuard 在 REQUEST 阶段完成（Phase 2c 落地）；
 * 本类内不调 StpUtil（避免 ThreadLocal 跨线程丢失）。
 * </p>
 *
 * @Author: MoYuan
 * @Date: 2026/2/25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiChatServiceImpl implements AiChatService {

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final AiSessionService aiSessionService;
    private final AiToolProvider aiToolProvider;
    private final PromptAssembler promptAssembler;
    private final RedisChatMemory redisChatMemory;

    @Qualifier("aiTaskExecutor")
    private final ExecutorService aiTaskExecutor;

    @Value("${spring.ai.openai.chat.options.model:deepseek-ai/DeepSeek-V3.2}")
    private String defaultModel;

    /**
     * SSE emitter timeout (ms). Note: this gates the HTTP response only;
     * the underlying virtual thread continues consuming the LLM stream
     * until upstream completes or errors. On container shutdown, in-flight
     * tasks may briefly delay close (aiTaskExecutor uses destroyMethod = "close").
     */
    private static final long SSE_TIMEOUT_MS = 120_000L;

    @Override
    public String chat(String question, String sessionId, Long userId, UserRoleEnum role) {
        String systemPrompt = buildSystemPrompt(role, userId);
        List<ToolCallback> tools = aiToolProvider.getTools(role, userId);

        var promptSpec = chatClient.prompt()
                .system(s -> s.text(systemPrompt))
                .advisors(advisor -> advisor.param(
                        ChatMemory.CONVERSATION_ID, sessionId))
                .user(question)
                .options(buildChatOptions());

        if (!tools.isEmpty()) {
            promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
        }

        String content = promptSpec.call().content();
        log.debug("AI chat: question={}, answer={}", question, content);
        touchSessionMeta(sessionId, question, content);
        return content;
    }

    @Override
    public SseEmitter chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        String messageId = "m_" + System.currentTimeMillis() + "_" + Long.toHexString(ThreadLocalRandom.current().nextLong());
        SseEventSender sender = new SseEventSender(emitter, objectMapper, messageId);

        emitter.onTimeout(() -> { sender.error("响应超时"); safeComplete(emitter); });
        emitter.onError(ex -> log.warn("SSE error, messageId={}", messageId, ex));

        aiTaskExecutor.execute(() ->
                runChatStream(question, sessionId, userId, role, sender, emitter, messageId));
        return emitter;
    }

    private void runChatStream(String question, String sessionId, Long userId, UserRoleEnum role,
                               SseEventSender sender, SseEmitter emitter, String messageId) {
        StringBuilder buf = new StringBuilder();
        try {
            String systemPrompt = buildSystemPrompt(role, userId);
            List<ToolCallback> tools = aiToolProvider.getTools(role, userId, sender);

            var promptSpec = chatClient.prompt()
                    .system(s -> s.text(systemPrompt))
                    .advisors(advisor -> advisor.param(
                            ChatMemory.CONVERSATION_ID, sessionId))
                    .user(question)
                    .options(buildChatOptions());

            if (!tools.isEmpty()) {
                promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
            }

            promptSpec.stream().content()
                    .timeout(Duration.ofMillis(SSE_TIMEOUT_MS))   // 上游 LLM 静默超时 → TimeoutException 落到 catch，避免虚拟线程在 blockLast 永久 park
                    .takeUntil(chunk -> {
                        boolean ok = sender.text(chunk);
                        if (ok) buf.append(chunk);
                        return !ok;     // P12: 客户端断连 → 取消上游订阅
                    })
                    .blockLast();   // Reactor 仅此一行

            sender.done();
            safeComplete(emitter);

            // 边缘任务 1：会话元信息
            Thread.ofVirtual().start(() -> touchSessionMeta(sessionId, question, buf.toString()));

            // 边缘任务 2：卡片持久化（仅在 sender 真实发出过卡片时才持久化）
            List<Object> cards = sender.emittedCards();
            if (!cards.isEmpty()) {
                Thread.ofVirtual().start(() -> {
                    try {
                        redisChatMemory.addMetadata(sessionId, "house_cards", cards);
                    } catch (Exception e) {
                        log.warn("persist cards failed, sessionId={}", sessionId, e);
                    }
                });
            }
        } catch (Exception e) {
            log.error("AI stream failed, messageId={}", messageId, e);
            sender.error("AI 回复失败：" + e.getMessage());
            safeComplete(emitter);   // P11: 必须 complete 释放 HTTP；safeComplete 兼顾 success/onTimeout 已 complete 的幂等场景
        }
    }

    /**
     * 幂等 complete：成功路径、catch 路径、onTimeout 三处都可能调用 emitter.complete()，
     * Spring 7 的 ResponseBodyEmitter.complete() 没有重入保护，会抛 IllegalStateException。
     * 此 helper 把第二次及以后的 complete 静默吞掉，避免 Tomcat 容器线程吃异常。
     */
    private static void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // already completed (race between success/catch path and onTimeout)
        }
    }

    private String buildSystemPrompt(UserRoleEnum role, Long userId) {
        return promptAssembler.build(role, userId, DateUtil.now());
    }

    private OpenAiChatOptions buildChatOptions() {
        return OpenAiChatOptions.builder()
                .model(defaultModel)
                .extraBody(Map.of("enable_thinking", false))
                .build();
    }

    /**
     * 将隔离会话ID（userId:sessionId）拆解后回写会话元信息。
     */
    private void touchSessionMeta(String isolatedSessionId, String question, String answer) {
        try {
            String[] parts = isolatedSessionId.split(":", 2);
            if (parts.length != 2) {
                return;
            }
            Long userId = Long.valueOf(parts[0]);
            String sessionId = parts[1];
            aiSessionService.touchSession(userId, sessionId, question, answer);
        } catch (Exception e) {
            log.warn("touch ai session meta failed, sessionId={}", isolatedSessionId, e);
        }
    }
}
