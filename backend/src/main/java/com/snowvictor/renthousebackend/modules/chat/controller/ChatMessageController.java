package com.snowvictor.renthousebackend.modules.chat.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.chat.dto.ReadSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.dto.SendMessageDTO;
import com.snowvictor.renthousebackend.modules.chat.service.ChatMessageService;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatMessagePageVO;
import com.snowvictor.renthousebackend.modules.chat.vo.SendMessageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "H5用户端-聊天消息", description = "聊天消息发送、分页、已读相关接口")
@RestController
@RequestMapping("/chat/message")
@RequiredArgsConstructor
public class ChatMessageController {

    private final ChatMessageService chatMessageService;

    /**
     * 发送聊天消息（HTTP 入口）
     */
    @PostMapping("/send")
    @Operation(summary = "发送聊天消息", description = "发送消息并返回服务端确认信息")
    public Result<SendMessageVO> send(@RequestBody @Valid SendMessageDTO dto) {
        return Result.success(chatMessageService.send(dto));
    }

    /**
     * 消息分页（游标）
     */
    @GetMapping("/page")
    @Operation(summary = "聊天消息分页", description = "按会话ID分页获取聊天消息列表")
    public Result<ChatMessagePageVO> page(@RequestParam Long sessionId,
                                          @RequestParam(required = false) Long cursorId,
                                          @RequestParam(required = false) Integer size) {
        return Result.success(chatMessageService.page(sessionId, cursorId, size));
    }

    /**
     * 标记会话已读
     */
    @PostMapping("/read")
    @Operation(summary = "标记会话已读", description = "将当前会话消息标记为已读并清空未读计数")
    public Result<Void> read(@RequestBody @Valid ReadSessionDTO dto) {
        chatMessageService.readSession(dto);
        return Result.success();
    }

}
