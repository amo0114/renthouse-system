package com.snowvictor.renthousebackend.modules.chat.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.chat.dto.DeleteSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.dto.StartSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.service.ChatSessionService;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatSessionListVO;
import com.snowvictor.renthousebackend.modules.chat.vo.StartSessionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "H5用户端-聊天会话", description = "聊天会话创建、列表、隐藏相关接口")
@RestController
@RequestMapping("/chat/session")
@RequiredArgsConstructor
public class ChatSessionController {

    private final ChatSessionService chatSessionService;

    /**
     * 创建/获取会话（模式B：按人唯一会话）
     */
    @PostMapping("/start")
    @Operation(summary = "创建或获取会话", description = "基于房源ID创建或获取租客与房东唯一会话")
    public Result<StartSessionVO> start(@RequestBody @Valid StartSessionDTO dto) {
        return Result.success(chatSessionService.startSession(dto.getHouseId()));
    }

    @GetMapping("/list")
    @Operation(summary = "会话列表", description = "分页获取当前用户的会话列表（游标分页）")
    public Result<ChatSessionListVO> list(@RequestParam(required = false) Integer size,
                                          @RequestParam(required = false) Long cursorLastMsgId,
                                          @RequestParam(required = false) Long cursorSessionId,
                                          @RequestParam String roleType) {
        return Result.success(chatSessionService.listMySessions(size, cursorLastMsgId, cursorSessionId, roleType));
    }

    @PostMapping("/hide")
    @Operation(summary = "隐藏会话", description = "仅隐藏当前用户侧会话，并清空对应未读数")
    public Result<Void> hide(@RequestBody @Valid DeleteSessionDTO dto) {
        chatSessionService.hideSession(dto);
        return Result.success();
    }
}
