package com.snowvictor.renthousebackend.modules.message.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.message.entity.SysMessage;
import com.snowvictor.renthousebackend.modules.message.mapper.SysMessageMapper;
import com.snowvictor.renthousebackend.modules.message.service.SysMessageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.chat.service.ChatSessionQueryService;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * 系统消息表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
public class SysMessageServiceImpl extends ServiceImpl<SysMessageMapper, SysMessage> implements SysMessageService {

    @Override
    public Page<SysMessage> myPage(PageQuery pageQuery) {
        Long userId = UserContext.getRequiredUserId();
        return this.lambdaQuery()
                .eq(SysMessage::getUserId, userId)
                .orderByDesc(SysMessage::getCreateTime)
                .orderByDesc(SysMessage::getId)
                .page(pageQuery.toPage());
    }

    @Override
    public void markRead(Long id) {
        Long userId = UserContext.getRequiredUserId();
        // 只能标记自己的消息
        this.lambdaUpdate()
                .eq(SysMessage::getId, id)
                .eq(SysMessage::getUserId, userId)
                .set(SysMessage::getIsRead, 1)
                .update();
    }

    @Override
    public void markAllRead() {
        Long userId = UserContext.getRequiredUserId();
        this.lambdaUpdate()
                .eq(SysMessage::getUserId, userId)
                .set(SysMessage::getIsRead, 1)
                .update();
    }

    private final ChatSessionQueryService chatSessionQueryService;

    @Override
    public com.snowvictor.renthousebackend.modules.message.vo.UnreadCountVO getUnreadCount() {
        Long userId = UserContext.getRequiredUserId();
        
        // 1. 系统消息未读数
        long sysUnread = this.lambdaQuery()
                .eq(SysMessage::getUserId, userId)
                .eq(SysMessage::getIsRead, 0)
                .count();
                
        // 2. 聊天消息未读数
        long chatUnread = chatSessionQueryService.getUnreadCountByUserId(userId);
        
        com.snowvictor.renthousebackend.modules.message.vo.UnreadCountVO vo = new com.snowvictor.renthousebackend.modules.message.vo.UnreadCountVO();
        vo.setSysUnreadCount(sysUnread);
        vo.setChatUnreadCount(chatUnread);
        return vo;
    }
}
