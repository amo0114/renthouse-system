package com.snowvictor.renthousebackend.modules.ai.moderation;

import com.snowvictor.renthousebackend.modules.ai.observability.AiMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * AI 内容审核 Advisor。
 * <p>
 * - 入参：取最后一条 {@link UserMessage}，交由 {@link ContentModerationService} 检测；命中则短路返回固定回答并记录审计。<br>
 * - 出参：累积流式分片并按片检测命中；命中时终止流、发出拦截消息，并补发终止信号给 memory/tail。<br>
 * </p>
 * <p>
 * Advisor 优先级高于 Memory（放在 memory 之前），避免拦截内容被写入历史。
 * </p>
 */
@Slf4j
@RequiredArgsConstructor
public class ModerationAdvisor implements CallAdvisor, StreamAdvisor {

    public static final int ORDER = Advisor.DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER - 100;

    private final ContentModerationService moderationService;
    private final ModerationAuditService auditService;
    private final AiMetrics aiMetrics;

    @Override
    public String getName() {
        return "ModerationAdvisor";
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        String userText = extractLatestUserText(request);
        ModerationResult result = moderationService.check(userText, CheckScene.INPUT);
        if (result.isBlocked()) {
            auditAsync(request, userText, result, CheckScene.INPUT);
            return buildBlockedResponse(request, result);
        }
        ChatClientResponse response = chain.nextCall(request);
        String answer = extractAssistantText(response);
        ModerationResult outCheck = moderationService.check(answer, CheckScene.OUTPUT);
        if (outCheck.isBlocked()) {
            auditAsync(request, answer, outCheck, CheckScene.OUTPUT);
            return buildBlockedResponse(request, outCheck);
        }
        return response;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        String userText = extractLatestUserText(request);
        ModerationResult inCheck = moderationService.check(userText, CheckScene.INPUT);
        if (inCheck.isBlocked()) {
            auditAsync(request, userText, inCheck, CheckScene.INPUT);
            return Flux.just(buildBlockedResponse(request, inCheck));
        }
        StringBuilder buffer = new StringBuilder();
        return chain.nextStream(request)
                .concatMap(chunk -> {
                    String text = extractAssistantText(chunk);
                    if (text != null && !text.isEmpty()) {
                        buffer.append(text);
                        ModerationResult check = moderationService.check(text, CheckScene.OUTPUT);
                        if (check.isBlocked()) {
                            auditAsync(request, buffer.toString(), check, CheckScene.OUTPUT);
                            return Flux.just(buildBlockedResponse(request, check));
                        }
                    }
                    return Flux.just(chunk);
                });
    }

    // ==================== helpers ====================

    private static String extractLatestUserText(ChatClientRequest request) {
        if (request == null || request.prompt() == null) return "";
        List<Message> messages = request.prompt().getInstructions();
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message msg = messages.get(i);
            if (msg.getMessageType() == MessageType.USER) {
                return msg.getText() == null ? "" : msg.getText();
            }
        }
        return "";
    }

    private static String extractAssistantText(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null
                || response.chatResponse().getResult() == null
                || response.chatResponse().getResult().getOutput() == null) {
            return "";
        }
        AssistantMessage out = response.chatResponse().getResult().getOutput();
        return out.getText() == null ? "" : out.getText();
    }

    private ChatClientResponse buildBlockedResponse(ChatClientRequest request, ModerationResult result) {
        AssistantMessage message = new AssistantMessage(result.getUserMessage());
        ChatResponse chatResponse = ChatResponse.builder()
                .generations(List.of(new Generation(message)))
                .build();
        return ChatClientResponse.builder()
                .chatResponse(chatResponse)
                .context(Map.copyOf(request.context()))
                .build();
    }

    private void auditAsync(ChatClientRequest request, String content,
                            ModerationResult result, CheckScene scene) {
        try {
            aiMetrics.incModerationBlock(result.getRuleType(), scene.name());
            // 从 context 读取 userId / sessionId（由 Service 层写入 advisor param）
            Object userIdObj = request.context().get("user_id");
            Object sessionIdObj = request.context().get("session_id");
            Long userId = userIdObj instanceof Long l ? l : null;
            String sessionId = sessionIdObj == null ? null : sessionIdObj.toString();
            auditService.record(userId, sessionId, content, result, scene);
        } catch (Exception e) {
            log.warn("Audit submit failed", e);
        }
    }
}
