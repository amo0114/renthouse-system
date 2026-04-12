package com.snowvictor.renthousebackend.modules.ai.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.ai.dto.AiSessionTitleDTO;
import com.snowvictor.renthousebackend.modules.ai.service.AiSessionService;
import com.snowvictor.renthousebackend.modules.ai.vo.AiMessagePageVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionCreateVO;
import com.snowvictor.renthousebackend.modules.ai.vo.AiSessionListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@Tag(name = "AI 会话管理")
@RestController
@RequestMapping("/ai/session")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiSessionController {

    private final AiSessionService aiSessionService;

    @PostMapping("/create")
    @Operation(summary = "创建会话")
    public Result<AiSessionCreateVO> create() {
        // 会话ID由后端生成，避免前端重复或冲突
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.success(aiSessionService.createSession(userId));
    }

    @GetMapping("/list")
    @Operation(summary = "会话列表")
    public Result<AiSessionListVO> list(@RequestParam(required = false) Integer page,
                                        @RequestParam(required = false) Integer size) {
        // 基于 Redis ZSet 倒序分页，按最近活跃时间排序
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.success(aiSessionService.listSessions(userId, page, size));
    }

    @GetMapping("/messages")
    @Operation(summary = "会话消息列表")
    public Result<AiMessagePageVO> messages(@RequestParam String sessionId,
                                            @RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        // 历史消息直接读取 ChatMemory Redis List，无需落库
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.success(aiSessionService.pageMessages(userId, sessionId, page, size));
    }

    @PatchMapping("/title")
    @Operation(summary = "修改会话标题")
    public Result<Void> updateTitle(@RequestBody @Valid AiSessionTitleDTO dto) {
        // 仅更新会话元信息，不影响 ChatMemory 内容
        Long userId = StpUtil.getLoginIdAsLong();
        aiSessionService.updateTitle(userId, dto.getSessionId(), dto.getTitle());
        return Result.success();
    }

    @DeleteMapping("/{sessionId}")
    @Operation(summary = "删除会话(软删除)")
    public Result<Void> delete(@PathVariable String sessionId) {
        // 软删除策略：移除索引并打 deleted 标记，便于后续恢复或审计扩展
        Long userId = StpUtil.getLoginIdAsLong();
        aiSessionService.deleteSession(userId, sessionId);
        return Result.success();
    }
}
