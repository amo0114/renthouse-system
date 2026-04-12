package com.snowvictor.renthousebackend.modules.ai.service.impl;

import cn.hutool.core.date.DateUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.dto.AiStreamEventDTO;
import com.snowvictor.renthousebackend.modules.ai.memory.RedisChatMemory;
import com.snowvictor.renthousebackend.modules.ai.prompt.PromptAssembler;
import com.snowvictor.renthousebackend.modules.ai.service.AiChatService;
import com.snowvictor.renthousebackend.modules.ai.service.AiSessionService;
import com.snowvictor.renthousebackend.modules.ai.tools.AiToolProvider;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * AI 对话服务实现（基于 Spring AI Advisor 体系 + Tool Calling）
 * <p>
 * 所有对话记忆、日志、安全防护均通过 Advisor 链自动处理，
 * Tool Calling 通过 AiToolProvider 按角色动态注入。
 * </p>
 * <p>
 * 注意：本类不依赖 Sa-Token（StpUtil），鉴权在 Controller 层的 Servlet 线程完成。
 * userId 和 role 由 Controller 提取后作为参数传入，避免 Reactor 异步线程丢失 ThreadLocal。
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

    @Value("${spring.ai.openai.chat.options.model:deepseek-ai/DeepSeek-V3.2}")
    private String defaultModel;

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
    public Flux<String> chatStream(String question, String sessionId, Long userId, UserRoleEnum role) {
        String systemPrompt = buildSystemPrompt(role, userId);
        List<ToolCallback> tools = aiToolProvider.getTools(role, userId);
        StringBuilder answerBuilder = new StringBuilder();

        var promptSpec = chatClient.prompt()
                .system(s -> s.text(systemPrompt))
                .advisors(advisor -> advisor.param(
                        ChatMemory.CONVERSATION_ID, sessionId))
                .user(question)
                .options(buildChatOptions());

        if (!tools.isEmpty()) {
            promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
        }

        return promptSpec.stream()
                .content()
                .doOnNext(chunk -> {
                    answerBuilder.append(chunk);
                    log.debug("AI stream: question={}, chunk={}", question, chunk);
                })
                .doOnComplete(() -> touchSessionMeta(sessionId, question, answerBuilder.toString()))
                .concatWith(Flux.just("[END]"));
    }

    @Override
    public Flux<String> chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role) {
        String systemPrompt = buildSystemPrompt(role, userId);
        AiToolProvider.ToolBundle bundle = aiToolProvider.getToolBundle(role, userId);
        List<ToolCallback> tools = bundle.tools();

        String messageId = "m_" + System.currentTimeMillis();
        String partId = "p_1";
        AtomicLong seq = new AtomicLong(1L);
        StringBuilder answerBuilder = new StringBuilder();

        Flux<String> headerEvents = Flux.just(
                buildEventJson("message.start", messageId, null, null, seq.getAndIncrement(), Map.of()),
                buildEventJson("part.start", messageId, partId, "markdown_text", seq.getAndIncrement(), Map.of())
        );

        var promptSpec = chatClient.prompt()
                .system(s -> s.text(systemPrompt))
                .advisors(advisor -> advisor.param(
                        ChatMemory.CONVERSATION_ID, sessionId))
                .user(question)
                .options(buildChatOptions());

        if (!tools.isEmpty()) {
            promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
        }

        Flux<String> contentEvents = promptSpec.stream()
                .content()
                .map(chunk -> {
                    answerBuilder.append(chunk);
                    return buildEventJson(
                            "part.delta",
                            messageId,
                            partId,
                            "markdown_text",
                            seq.getAndIncrement(),
                            Map.of("text", chunk)
                    );
                })
                .doOnNext(eventJson -> log.debug("AI stream v2 event: question={}, data={}", question, eventJson));

        // 使用 defer 延迟构建尾部事件，确保 seq 正确且 houseCards 已收集完毕
        Flux<String> tailEvents = Flux.defer(() -> {
            List<String> events = new ArrayList<>();

            // 关闭 markdown part
            events.add(buildEventJson("part.done", messageId, partId, "markdown_text", seq.getAndIncrement(), Map.of()));

            // 追加结构化房源卡片
            List<Map<String, Object>> cards = bundle.houseCards();
            for (int i = 0; i < cards.size(); i++) {
                String cardPartId = "p_house_" + (i + 1);
                events.add(buildEventJson("part.start", messageId, cardPartId, "house_card", seq.getAndIncrement(), Map.of()));
                events.add(buildEventJson("part.done", messageId, cardPartId, "house_card", seq.getAndIncrement(), cards.get(i)));
            }

            // 持久化卡片数据到 ChatMemory（供历史消息还原）
            if (!cards.isEmpty()) {
                try {
                    redisChatMemory.addMetadata(sessionId, "house_cards", cards);
                } catch (Exception e) {
                    log.warn("Failed to store house cards metadata, sessionId={}", sessionId, e);
                }
            }

            // 关闭 message
            events.add(buildEventJson("message.done", messageId, null, null, seq.getAndIncrement(), Map.of()));
            events.add(buildEventJson("done", messageId, null, null, seq.getAndIncrement(), Map.of()));
            return Flux.fromIterable(events);
        });

        return headerEvents.concatWith(contentEvents)
                .doOnComplete(() -> touchSessionMeta(sessionId, question, answerBuilder.toString()))
                .concatWith(tailEvents);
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

    private String buildEventJson(String event, String messageId, String partId, String partType, Long seq,
                                  Map<String, Object> payload) {
        AiStreamEventDTO dto = AiStreamEventDTO.builder()
                .version("2")
                .event(event)
                .messageId(messageId)
                .partId(partId)
                .role("assistant")
                .partType(partType)
                .seq(seq)
                .payload(payload)
                .ts(System.currentTimeMillis())
                .build();
        try {
            return objectMapper.writeValueAsString(dto);
        } catch (JsonProcessingException e) {
            log.error("Serialize ai stream event failed, event={}", event, e);
            return "{\"version\":\"2\",\"event\":\"error\",\"payload\":{\"message\":\"serialize failed\"}}";
        }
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
