package com.snowvictor.renthousebackend.modules.ai.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.ai.dto.ChatDTO;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * @Author: MoYuan
 * @Date: 2026/2/25
 * @Description: AI 聊天接口
 */
@Tag(name = "AI 对话")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiChatController {

    private final AiChatService aiChatService;

    @Operation(summary = "AI 智能对话", description = "同步对话，返回完整回答")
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
     * SSE 流式对话（单一事件协议：text / card / error / done）
     * <p>
     * 鉴权由 SaInterceptorAsyncGuard 在 REQUEST 阶段完成（Phase 2c 落地）；
     * 在那之前本端点鉴权处于过渡状态。
     * </p>
     */
    @Operation(summary = "AI 流式对话(v2)", description = "SSE 流式 + 结构化卡片实时交错")
    @PostMapping(value = "/stream/v2", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStreamV2(@RequestBody @Valid ChatDTO chatDTO) {
        Long userId = StpUtil.getLoginIdAsLong();
        UserRoleEnum role = UserContext.getRole();
        String isolatedSessionId = userId + ":" + chatDTO.getSessionId();
        return aiChatService.chatStreamV2(
                chatDTO.getQuestion(), isolatedSessionId, userId, role);
    }
}
