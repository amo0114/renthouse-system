package com.snowvictor.renthousebackend.modules.chat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatSessionMapper;
import com.snowvictor.renthousebackend.modules.chat.service.ChatSessionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatSessionQueryServiceImpl implements ChatSessionQueryService {

    private final ChatSessionMapper chatSessionMapper;

    @Override
    public long getUnreadCountByUserId(Long userId) {
        if (userId == null) {
            return 0L;
        }

        long tenantUnread = chatSessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .eq(ChatSession::getTenantId, userId)
                        .eq(ChatSession::getTenantDeleted, 0)
                        .eq(ChatSession::getStatus, 1)
                        .eq(ChatSession::getIsDeleted, (byte) 0)
        ).stream().mapToLong(ChatSession::getTenantUnreadCount).sum();

        long landlordUnread = chatSessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .eq(ChatSession::getLandlordId, userId)
                        .eq(ChatSession::getLandlordDeleted, 0)
                        .eq(ChatSession::getStatus, 1)
                        .eq(ChatSession::getIsDeleted, (byte) 0)
        ).stream().mapToLong(ChatSession::getLandlordUnreadCount).sum();

        return tenantUnread + landlordUnread;
    }
}
