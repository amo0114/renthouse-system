package com.snowvictor.renthousebackend.modules.ai.service.impl;

import cn.hutool.core.date.DateUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.billing.AiTokenUsageService;
import com.snowvictor.renthousebackend.modules.ai.dto.AiStreamEventDTO;
import com.snowvictor.renthousebackend.modules.ai.memory.RedisChatMemory;
import com.snowvictor.renthousebackend.modules.ai.observability.AiMdcContext;
import com.snowvictor.renthousebackend.modules.ai.observability.AiMetrics;
import com.snowvictor.renthousebackend.modules.ai.prompt.PromptAssembler;
import com.snowvictor.renthousebackend.modules.ai.service.AiChatService;
import com.snowvictor.renthousebackend.modules.ai.service.AiSessionService;
import com.snowvictor.renthousebackend.modules.ai.tools.AiToolProvider;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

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
    private final AiTokenUsageService aiTokenUsageService;
    private final AiMetrics aiMetrics;

    @Value("${spring.ai.openai.chat.options.model:deepseek-ai/DeepSeek-V3.2}")
    private String defaultModel;

    @Override
    public String chat(String question, String sessionId, Long userId, UserRoleEnum role) {
        String traceId = AiMdcContext.newTraceId();
        AiMdcContext.put(traceId, userId, unisolateSessionId(sessionId), roleTag(role));
        try {
            String systemPrompt = buildSystemPrompt(role, userId);
            List<ToolCallback> tools = aiToolProvider.getTools(role, userId);

            var promptSpec = chatClient.prompt()
                    .system(s -> s.text(systemPrompt))
                    .advisors(advisor -> advisor
                            .param(ChatMemory.CONVERSATION_ID, sessionId)
                            .param("user_id", userId)
                            .param("session_id", sessionId))
                    .user(question)
                    .options(buildChatOptions());

            if (!tools.isEmpty()) {
                promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
            }

            ChatClientResponse response = promptSpec.call().chatClientResponse();
            String content = extractText(response);
            recordUsage(userId, sessionId, response == null ? null : response.chatResponse());
            aiMetrics.incRequest(roleTag(role), defaultModel, "success");
            log.info("ai.chat.done mode=call len={} toolCount={}", content.length(), tools.size());
            touchSessionMeta(sessionId, question, content);
            return content;
        } catch (RuntimeException ex) {
            aiMetrics.incRequest(roleTag(role), defaultModel, "error");
            log.warn("ai.chat.error mode=call reason={}", ex.getClass().getSimpleName());
            throw ex;
        } finally {
            AiMdcContext.clear();
        }
    }

    @Override
    public Flux<String> chatStream(String question, String sessionId, Long userId, UserRoleEnum role) {
        String traceId = AiMdcContext.newTraceId();
        AiMdcContext.put(traceId, userId, unisolateSessionId(sessionId), roleTag(role));
        String systemPrompt = buildSystemPrompt(role, userId);
        List<ToolCallback> tools = aiToolProvider.getTools(role, userId);
        StringBuilder answerBuilder = new StringBuilder();

        var promptSpec = chatClient.prompt()
                .system(s -> s.text(systemPrompt))
                .advisors(advisor -> advisor
                        .param(ChatMemory.CONVERSATION_ID, sessionId)
                        .param("user_id", userId)
                        .param("session_id", sessionId))
                .user(question)
                .options(buildChatOptions());

        if (!tools.isEmpty()) {
            promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
        }

        AtomicReference<ChatResponse> lastResponseRef = new AtomicReference<>();
        long startNanos = System.nanoTime();
        AtomicLong firstTokenNanos = new AtomicLong(0L);
        String roleTag = roleTag(role);
        return promptSpec.stream()
                .chatResponse()
                .doOnNext(cr -> {
                    lastResponseRef.set(cr);
                    String chunk = extractChunkText(cr);
                    if (chunk != null && !chunk.isEmpty()) {
                        if (firstTokenNanos.get() == 0L) {
                            firstTokenNanos.set(System.nanoTime());
                            aiMetrics.recordFirstTokenLatency(firstTokenNanos.get() - startNanos);
                            log.info("ai.chat.first_token mode=stream elapsedMs={}",
                                    (firstTokenNanos.get() - startNanos) / 1_000_000L);
                        }
                        answerBuilder.append(chunk);
                    }
                })
                .map(AiChatServiceImpl::extractChunkText)
                .filter(s -> s != null && !s.isEmpty())
                .doOnComplete(() -> {
                    touchSessionMeta(sessionId, question, answerBuilder.toString());
                    recordUsage(userId, sessionId, lastResponseRef.get());
                    aiMetrics.incRequest(roleTag, defaultModel, "success");
                    log.info("ai.chat.done mode=stream len={}", answerBuilder.length());
                })
                .doOnError(e -> {
                    aiMetrics.incRequest(roleTag, defaultModel, "error");
                    log.warn("ai.chat.error mode=stream reason={}", e.getClass().getSimpleName());
                })
                .doFinally(sig -> AiMdcContext.clear())
                .concatWith(Flux.just("[END]"));
    }

    @Override
    public Flux<String> chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role) {
        String traceId = AiMdcContext.newTraceId();
        AiMdcContext.put(traceId, userId, unisolateSessionId(sessionId), roleTag(role));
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
                .advisors(advisor -> advisor
                        .param(ChatMemory.CONVERSATION_ID, sessionId)
                        .param("user_id", userId)
                        .param("session_id", sessionId))
                .user(question)
                .options(buildChatOptions());

        if (!tools.isEmpty()) {
            promptSpec.toolCallbacks(tools.toArray(new ToolCallback[0]));
        }

        AtomicReference<ChatResponse> lastResponseRef = new AtomicReference<>();
        long startNanos = System.nanoTime();
        AtomicLong firstTokenNanos = new AtomicLong(0L);
        String roleTag = roleTag(role);
        Flux<String> contentEvents = promptSpec.stream()
                .chatResponse()
                .doOnNext(cr -> {
                    lastResponseRef.set(cr);
                    String chunk = extractChunkText(cr);
                    if (chunk != null && !chunk.isEmpty() && firstTokenNanos.get() == 0L) {
                        firstTokenNanos.set(System.nanoTime());
                        aiMetrics.recordFirstTokenLatency(firstTokenNanos.get() - startNanos);
                        log.info("ai.chat.first_token mode=stream_v2 elapsedMs={}",
                                (firstTokenNanos.get() - startNanos) / 1_000_000L);
                    }
                })
                .map(AiChatServiceImpl::extractChunkText)
                .filter(s -> s != null && !s.isEmpty())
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
                });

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
                .doOnComplete(() -> {
                    touchSessionMeta(sessionId, question, answerBuilder.toString());
                    recordUsage(userId, sessionId, lastResponseRef.get());
                    aiMetrics.incRequest(roleTag, defaultModel, "success");
                    log.info("ai.chat.done mode=stream_v2 len={}", answerBuilder.length());
                })
                .doOnError(e -> {
                    aiMetrics.incRequest(roleTag, defaultModel, "error");
                    log.warn("ai.chat.error mode=stream_v2 reason={}", e.getClass().getSimpleName());
                })
                .concatWith(tailEvents)
                .doFinally(sig -> AiMdcContext.clear());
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

    private static String extractText(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null
                || response.chatResponse().getResult() == null
                || response.chatResponse().getResult().getOutput() == null) {
            return "";
        }
        String text = response.chatResponse().getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    private static String extractChunkText(ChatResponse chatResponse) {
        if (chatResponse == null || chatResponse.getResult() == null
                || chatResponse.getResult().getOutput() == null) {
            return "";
        }
        String text = chatResponse.getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    /**
     * 从模型响应中提取 Usage 并触发计量/落库。
     * 单次 call 场景 response 为完整响应；流式场景 response 为最后一个 chunk，
     * 大多数 OpenAI 兼容实现会把 usage 放在最终 chunk 的 metadata 里。
     */
    private void recordUsage(Long userId, String isolatedSessionId, ChatResponse response) {
        if (response == null || response.getMetadata() == null) return;
        Usage usage = response.getMetadata().getUsage();
        if (usage == null) return;
        Integer input = usage.getPromptTokens();
        Integer output = usage.getCompletionTokens();
        if ((input == null || input == 0) && (output == null || output == 0)) return;
        if (input != null) aiMetrics.incTokens("input", defaultModel, input);
        if (output != null) aiMetrics.incTokens("output", defaultModel, output);
        String[] parts = isolatedSessionId == null ? new String[0] : isolatedSessionId.split(":", 2);
        String sessionId = parts.length == 2 ? parts[1] : isolatedSessionId;
        aiTokenUsageService.record(userId, sessionId, defaultModel, input, output);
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

    private static String unisolateSessionId(String isolatedSessionId) {
        if (isolatedSessionId == null) return null;
        int idx = isolatedSessionId.indexOf(':');
        return idx >= 0 ? isolatedSessionId.substring(idx + 1) : isolatedSessionId;
    }

    private static String roleTag(UserRoleEnum role) {
        return role == null ? "unknown" : role.name().toLowerCase();
    }
}
