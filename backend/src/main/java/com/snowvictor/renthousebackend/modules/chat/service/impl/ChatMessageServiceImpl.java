package com.snowvictor.renthousebackend.modules.chat.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.modules.chat.dto.ReadSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.dto.SendMessageDTO;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatMessage;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatMessageMapper;
import com.snowvictor.renthousebackend.modules.chat.service.ChatMessageService;
import com.snowvictor.renthousebackend.modules.chat.service.ChatSessionService;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatMessageItemVO;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatMessagePageVO;
import com.snowvictor.renthousebackend.modules.chat.vo.SendMessageVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMessageServiceImpl extends ServiceImpl<ChatMessageMapper, ChatMessage> implements ChatMessageService {

    private final ChatSessionService chatSessionService;
    private final WsPushService wsPushService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void readSession(ReadSessionDTO dto) {
        Long me = StpUtil.getLoginIdAsLong();
        Long sessionId = dto.getSessionId();

        ChatSession session = chatSessionService.getById(sessionId);
        if (session == null || (session.getIsDeleted() != null && session.getIsDeleted() == 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }

        boolean amTenant = me.equals(session.getTenantId());
        boolean amLandlord = me.equals(session.getLandlordId());
        if (!amTenant && !amLandlord) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }

        Long lastMsgId = session.getLastMsgId() == null ? 0L : session.getLastMsgId();
        if (lastMsgId <= 0) {
            // 没消息也算读过：只需要把未读清 0 即可
            if (amTenant) {
                chatSessionService.lambdaUpdate()
                        .eq(ChatSession::getId, sessionId)
                        .set(ChatSession::getTenantUnreadCount, 0)
                        .update();
            } else {
                chatSessionService.lambdaUpdate()
                        .eq(ChatSession::getId, sessionId)
                        .set(ChatSession::getLandlordUnreadCount, 0)
                        .update();
            }
            return;
        }

        // 1) 写会话级读进度 + 清未读（强校准）
        if (amTenant) {
            chatSessionService.lambdaUpdate()
                    .eq(ChatSession::getId, sessionId)
                    .set(ChatSession::getTenantReadMsgId, lastMsgId)
                    .set(ChatSession::getTenantUnreadCount, 0)
                    .update();
        } else {
            chatSessionService.lambdaUpdate()
                    .eq(ChatSession::getId, sessionId)
                    .set(ChatSession::getLandlordReadMsgId, lastMsgId)
                    .set(ChatSession::getLandlordUnreadCount, 0)
                    .update();
        }

        // 2) 可选：批量标记消息已读（用于已读回执/后台统计）
        //    如果你暂时不做“已读气泡”，这段可以先注释掉。
        LocalDateTime now = LocalDateTime.now();
        this.lambdaUpdate()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getToUserId, me)
                .eq(ChatMessage::getIsRead, 0)
                .set(ChatMessage::getIsRead, 1)
                .set(ChatMessage::getReadTime, now)
                .update();
    }

    @Override
    public ChatMessagePageVO page(Long sessionId, Long cursorId, Integer size) {
        Long me = StpUtil.getLoginIdAsLong();

        if (sessionId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }
        int pageSize = (size == null || size <= 0 || size > 50) ? 20 : size;

        // 1) 校验会话 + 权限
        ChatSession session = chatSessionService.getById(sessionId);
        if (session == null || (session.getIsDeleted() != null && session.getIsDeleted() == 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }
        boolean amTenant = me.equals(session.getTenantId());
        boolean amLandlord = me.equals(session.getLandlordId());
        if (!amTenant && !amLandlord) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }

        // 2) 游标分页查询（按 id DESC）
        List<ChatMessage> rows = this.lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getIsDeleted, (byte) 0)
                .lt(cursorId != null && cursorId > 0, ChatMessage::getId, cursorId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + (pageSize + 1)) // 多取1条判断hasMore
                .list();

        boolean hasMore = rows.size() > pageSize;
        if (hasMore) {
            rows = rows.subList(0, pageSize);
        }

        // 3) 转 VO，并反转为时间正序（前端更好渲染）
        List<ChatMessageItemVO> list = new ArrayList<>(rows.size());
        for (ChatMessage m : rows) {
            list.add(toItemVO(m));
        }
        Collections.reverse(list);

        // 4) nextCursorId：用本次返回中“最小的消息id”
        Long nextCursorId = null;
        if (!rows.isEmpty()) {
            long minId = rows.get(rows.size() - 1).getId(); // rows还是 DESC
            nextCursorId = minId;
        }

        ChatMessagePageVO res = new ChatMessagePageVO();
        res.setList(list);
        res.setHasMore(hasMore);
        res.setNextCursorId(nextCursorId);
        return res;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SendMessageVO send(SendMessageDTO dto) {

        Long me = StpUtil.getLoginIdAsLong();
        if (dto.getSessionId() == null) {
            throw new BusinessException(ResultCode.PARAM_FORMAT_ERROR);
        }

        // 1) 校验会话存在 & 我是参与者
        ChatSession session = chatSessionService.getById(dto.getSessionId());
        if (session == null || session.getIsDeleted() != null && session.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.PARAM_FORMAT_ERROR);
        }

        boolean amTenant = me.equals(session.getTenantId());
        boolean amLandlord = me.equals(session.getLandlordId());
        if (!amTenant && !amLandlord) {
            throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
        }

        Long toUserId = amTenant ? session.getLandlordId() : session.getTenantId();

        // 2) 组装消息实体
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(session.getId());
        msg.setFromUserId(me);
        msg.setToUserId(toUserId);
        msg.setClientMsgId(dto.getClientMsgId());

        msg.setContentType(dto.getContentType());
        msg.setContent(dto.getContent());

        msg.setHouseId(dto.getHouseId());
        msg.setFileId(dto.getFileId());
        msg.setBizType(dto.getBizType());
        msg.setBizId(dto.getBizId());

        msg.setServerStatus(1);
        msg.setIsRead(0);
        msg.setIsRecalled(0);
        msg.setCreateTime(LocalDateTime.now());
        msg.setIsDeleted((byte) 0);

        // 3) 幂等插入：uk_client_msg(session_id, from_user_id, client_msg_id)
        boolean idempotentHit = false;
        try {
            this.save(msg);
        } catch (DuplicateKeyException e) {
            // 重复发送：查出已存在的消息并返回
            idempotentHit = true;
            ChatMessage existed = this.lambdaQuery()
                    .eq(ChatMessage::getSessionId, session.getId())
                    .eq(ChatMessage::getFromUserId, me)
                    .eq(ChatMessage::getClientMsgId, dto.getClientMsgId())
                    .one();
            if (existed == null) {
                // 极低概率：并发异常，直接抛，让上层重试
                throw e;
            }
            if (existed.getServerStatus() == null || existed.getServerStatus() != 2) {
                ChatMessageItemVO wsMessage = toItemVO(existed);
                boolean delivered = wsPushService.pushToUser(existed.getToUserId(), "CHAT_MESSAGE", wsMessage);
                if (delivered) {
                    this.lambdaUpdate()
                            .eq(ChatMessage::getId, existed.getId())
                            .set(ChatMessage::getServerStatus, 2)
                            .update();
                    existed.setServerStatus(2);
                }
            }
            return toVO(existed, true);
        }

        // 4) 更新会话快照 + 未读数（对端 +1）
        String digest = buildDigest(dto.getContentType(), dto.getContent());
        ChatSession upd = new ChatSession();
        upd.setId(session.getId());
        upd.setLastMsgId(msg.getId());
        upd.setLastMsgType(dto.getContentType());
        upd.setLastMsgContent(digest);
        upd.setLastMsgSenderId(me);
        upd.setLastMsgTime(msg.getCreateTime());

        if (dto.getHouseId() != null) {
            upd.setLastHouseId(dto.getHouseId());
        }

        // 对端如果删过会话，恢复
        if (amTenant) {
            upd.setLandlordDeleted(0);
        } else {
            upd.setTenantDeleted(0);
        }

        // 乐观锁靠 @Version 自动处理（updateById 会带 version）
        // 但这里我们用“增量更新 unread_count”，用 lambdaUpdate 更稳
        // 先更新快照（version +1）
        chatSessionService.updateById(upd);

        // 再增量更新未读（避免覆盖）
        if (amTenant) {
            chatSessionService.lambdaUpdate()
                    .eq(ChatSession::getId, session.getId())
                    .set(ChatSession::getLandlordDeleted, 0)
                    .set(ChatSession::getStatus, 1)
                    .setSql("landlord_unread_count = landlord_unread_count + 1")
                    .update();
        } else {
            chatSessionService.lambdaUpdate()
                    .eq(ChatSession::getId, session.getId())
                    .set(ChatSession::getTenantDeleted, 0)
                    .set(ChatSession::getStatus, 1)
                    .setSql("tenant_unread_count = tenant_unread_count + 1")
                    .update();
        }

        // 5) WS 推送给对端（在线即时收，离线走补发）
        ChatMessageItemVO wsMessage = toItemVO(msg);
        boolean delivered = wsPushService.pushToUser(toUserId, "CHAT_MESSAGE", wsMessage);
        if (delivered) {
            this.lambdaUpdate()
                    .eq(ChatMessage::getId, msg.getId())
                    .set(ChatMessage::getServerStatus, 2)
                    .update();
        }

        // 6) 返回
        return toVO(msg, idempotentHit);
    }

    @Override
    public List<ChatMessageItemVO> listUnreadForUser(Long userId, int limit) {
        if (userId == null || limit <= 0) {
            return Collections.emptyList();
        }

        List<ChatMessage> rows = this.lambdaQuery()
                .eq(ChatMessage::getToUserId, userId)
                .eq(ChatMessage::getIsRead, 0)
                .eq(ChatMessage::getIsDeleted, (byte) 0)
                .and(wrapper -> wrapper.eq(ChatMessage::getServerStatus, 1)
                        .or()
                        .isNull(ChatMessage::getServerStatus))
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + limit)
                .list();

        if (rows.isEmpty()) {
            return Collections.emptyList();
        }

        List<ChatMessageItemVO> list = new ArrayList<>(rows.size());
        for (ChatMessage m : rows) {
            list.add(toItemVO(m));
        }
        Collections.reverse(list);
        return list;
    }

    @Override
    public void markDelivered(List<Long> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) {
            return;
        }
        this.lambdaUpdate()
                .in(ChatMessage::getId, messageIds)
                .set(ChatMessage::getServerStatus, 2)
                .update();
    }

    private SendMessageVO toVO(ChatMessage msg, boolean idempotentHit) {
        SendMessageVO vo = new SendMessageVO();
        vo.setMessageId(msg.getId());
        vo.setSessionId(msg.getSessionId());
        vo.setFromUserId(msg.getFromUserId());
        vo.setToUserId(msg.getToUserId());
        vo.setClientMsgId(msg.getClientMsgId());
        vo.setContentType(msg.getContentType());
        vo.setContent(msg.getContent());
        vo.setHouseId(msg.getHouseId());
        vo.setFileId(msg.getFileId());
        vo.setBizType(msg.getBizType());
        vo.setBizId(msg.getBizId());
        vo.setCreateTime(msg.getCreateTime());
        vo.setIdempotentHit(idempotentHit);
        return vo;
    }

    private String buildDigest(Integer contentType, String content) {
        if (contentType == null) return null;
        return switch (contentType) {
            case 1 -> StrUtil.sub(content, 0, 200);
            case 2 -> "[图片]";
            case 3 -> "[房源卡片]";
            case 4 -> "[系统消息]";
            default -> StrUtil.sub(content, 0, 200);
        };
    }

    private ChatMessageItemVO toItemVO(ChatMessage m) {
        ChatMessageItemVO vo = new ChatMessageItemVO();
        vo.setId(m.getId());
        vo.setSessionId(m.getSessionId());
        vo.setFromUserId(m.getFromUserId());
        vo.setToUserId(m.getToUserId());
        vo.setClientMsgId(m.getClientMsgId());
        vo.setContentType(m.getContentType());
        vo.setContent(m.getContent());
        vo.setHouseId(m.getHouseId());
        vo.setFileId(m.getFileId());
        vo.setBizType(m.getBizType());
        vo.setBizId(m.getBizId());
        vo.setIsRead(m.getIsRead());
        vo.setReadTime(m.getReadTime());
        vo.setIsRecalled(m.getIsRecalled());
        vo.setRecallTime(m.getRecallTime());
        vo.setCreateTime(m.getCreateTime());
        return vo;
    }
}
