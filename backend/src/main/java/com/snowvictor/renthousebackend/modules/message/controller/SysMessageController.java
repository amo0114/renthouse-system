package com.snowvictor.renthousebackend.modules.message.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 系统消息表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "消息通知")
@RestController
@RequestMapping("/message/sysMessage")
@RequiredArgsConstructor
public class SysMessageController {

    private final SysMessageService sysMessageService;

    @Operation(summary = "我的消息分页查询")
    @GetMapping("/myPage")
    public Result<Page<SysMessage>> myPage(PageQuery pageQuery) {
        Page<SysMessage> page = sysMessageService.myPage(pageQuery);
        return Result.success(page);
    }

    @Operation(summary = "标记消息已读")
    @PostMapping("/markRead/{id}")
    public Result<Void> markRead(@PathVariable Long id) {
        sysMessageService.markRead(id);
        return Result.success();
    }

    @Operation(summary = "全部标记已读")
    @PostMapping("/markAllRead")
    public Result<Void> markAllRead() {
        sysMessageService.markAllRead();
        return Result.success();
    }

    @Operation(summary = "获取未读消息计数")
    @GetMapping("/unreadCount")
    public Result<com.snowvictor.renthousebackend.modules.message.vo.UnreadCountVO> getUnreadCount() {
        return Result.success(sysMessageService.getUnreadCount());
    }
}
