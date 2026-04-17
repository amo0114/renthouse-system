package com.snowvictor.renthousebackend.modules.ai.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.ai.dto.ChatDTO;
import com.snowvictor.renthousebackend.modules.ai.ratelimit.AiRateLimit;
import com.snowvictor.renthousebackend.modules.ai.service.AiChatService;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * @Author: MoYuan
 * @Date: 2026/2/25
 * @Description: AI 聊天接口
 */
@Tag(name = "AI 模块")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiChatController {

    private final AiChatService aiChatService;

    @Operation(summary = "AI 智能对话", description = "同步对话，返回完整回答")
    @AiRateLimit
    @PostMapping("/chat")
    public Result<String> chat(@RequestBody @Valid ChatDTO chatDTO) {
        Long userId = StpUtil.getLoginIdAsLong();
        UserRoleEnum role = UserContext.getRole();
        String isolatedSessionId = userId + ":" + chatDTO.getSessionId();
        return Result.success(aiChatService.chat(
                chatDTO.getQuestion(),
                isolatedSessionId,
                userId,
                role
        ));
    }

    /**
     * SSE 流式对话
     * <p>
     * 注意：/ai/stream 已从 Sa-Token 拦截器中排除（异步线程无法访问 ThreadLocal），
     * 因此在此处手动校验登录状态（当前仍在 Servlet 线程，Sa-Token 可用）。
     * </p>
     */
    @Operation(summary = "AI 流式对话", description = "SSE 流式对话")
    @AiRateLimit
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestBody @Valid ChatDTO chatDTO) {
        try {
            StpUtil.checkLogin();
            Long userId = StpUtil.getLoginIdAsLong();
            UserRoleEnum role = UserContext.getRole();
            String isolatedSessionId = userId + ":" + chatDTO.getSessionId();
            return aiChatService.chatStream(
                    chatDTO.getQuestion(),
                    isolatedSessionId,
                    userId,
                    role
            );
        } catch (Exception e) {
            return Flux.just("登录已失效，请重新登录", "[END]");
        }
    }

    /**
     * SSE 流式对话（v2 事件协议）
     */
    @Operation(summary = "AI 流式对话(v2)", description = "SSE 事件流，支持 Markdown + 结构化内容扩展")
    @AiRateLimit
    @PostMapping(value = "/stream/v2", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStreamV2(@RequestBody @Valid ChatDTO chatDTO) {
        try {
            StpUtil.checkLogin();
            Long userId = StpUtil.getLoginIdAsLong();
            UserRoleEnum role = UserContext.getRole();
            String isolatedSessionId = userId + ":" + chatDTO.getSessionId();
            return aiChatService.chatStreamV2(
                    chatDTO.getQuestion(),
                    isolatedSessionId,
                    userId,
                    role
            );
        } catch (Exception e) {
            String now = String.valueOf(System.currentTimeMillis());
            String errorEvent = "{\"version\":\"2\",\"event\":\"error\",\"messageId\":\"m_" + now
                    + "\",\"role\":\"assistant\",\"payload\":{\"message\":\"登录已失效，请重新登录\"},\"ts\":" + now + "}";
            String doneEvent = "{\"version\":\"2\",\"event\":\"done\",\"messageId\":\"m_" + now
                    + "\",\"role\":\"assistant\",\"payload\":{},\"ts\":" + now + "}";
            return Flux.just(errorEvent, doneEvent);
        }
    }
}
