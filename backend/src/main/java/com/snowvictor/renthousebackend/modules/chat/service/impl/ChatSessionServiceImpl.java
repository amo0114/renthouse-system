package com.snowvictor.renthousebackend.modules.chat.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;

import com.snowvictor.renthousebackend.modules.chat.dto.DeleteSessionDTO;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatSessionMapper;
import com.snowvictor.renthousebackend.modules.chat.service.ChatSessionService;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatSessionListItemVO;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatSessionListVO;
import com.snowvictor.renthousebackend.modules.chat.vo.StartSessionVO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ChatSessionServiceImpl extends ServiceImpl<ChatSessionMapper, ChatSession> implements ChatSessionService {

    private final HouseService houseService;
    private final SysUserService sysUserService;

    @Override
    public ChatSessionListVO listMySessions(Integer size, Long cursorLastMsgId) {
        Long me = StpUtil.getLoginIdAsLong();
        int pageSize = (size == null || size <= 0 || size > 50) ? 20 : size;

        // 1) 我是租客还是房东？
        // 你的 sys_user.role: 1管理员 2房东 3租客
        // 这里为了稳妥：同时查 tenant/landlord 两套，谁有就走谁（避免你以后有双身份）
        // 但列表语义上：客户端应该知道自己是租客端/房东端。
        // 我先给你“自动判断”的实现：优先按租客查，没有再按房东查。
        List<ChatSession> rows = this.lambdaQuery()
                .eq(ChatSession::getTenantId, me)
                .eq(ChatSession::getTenantDeleted, 0)
                .eq(ChatSession::getStatus, 1)
                .eq(ChatSession::getIsDeleted, (byte) 0)
                .lt(cursorLastMsgId != null && cursorLastMsgId > 0, ChatSession::getLastMsgId, cursorLastMsgId)
                .orderByDesc(ChatSession::getLastMsgId)
                .last("LIMIT " + (pageSize + 1))
                .list();

        boolean amTenant = true;
        if (rows.isEmpty()) {
            amTenant = false;
            rows = this.lambdaQuery()
                    .eq(ChatSession::getLandlordId, me)
                    .eq(ChatSession::getLandlordDeleted, 0)
                    .eq(ChatSession::getStatus, 1)
                    .eq(ChatSession::getIsDeleted, (byte) 0)
                    .lt(cursorLastMsgId != null && cursorLastMsgId > 0, ChatSession::getLastMsgId, cursorLastMsgId)
                    .orderByDesc(ChatSession::getLastMsgId)
                    .last("LIMIT " + (pageSize + 1))
                    .list();
        }

        boolean hasMore = rows.size() > pageSize;
        if (hasMore) {
            rows = rows.subList(0, pageSize);
        }

        // 2) 批量取对端用户信息
        Set<Long> peerIds = new HashSet<>();
        for (ChatSession s : rows) {
            peerIds.add(amTenant ? s.getLandlordId() : s.getTenantId());
        }

        Map<Long, SysUser> peerMap = new HashMap<>();
        if (!peerIds.isEmpty()) {
            List<SysUser> peerUsers = sysUserService.listByIds(peerIds);
            for (SysUser u : peerUsers) {
                peerMap.put(u.getId(), u);
            }
        }

        // 3) 组装 VO
        List<ChatSessionListItemVO> list = new ArrayList<>(rows.size());
        for (ChatSession s : rows) {
            Long peerId = amTenant ? s.getLandlordId() : s.getTenantId();
            SysUser peer = peerMap.get(peerId);

            ChatSessionListItemVO vo = new ChatSessionListItemVO();
            vo.setSessionId(s.getId());
            vo.setTenantId(s.getTenantId());
            vo.setLandlordId(s.getLandlordId());

            vo.setPeerUserId(peerId);
            if (peer != null) {
                // 你项目里房东/租客昵称字段：优先 real_name，其次 nickname
                vo.setPeerName(peer.getRealName() != null ? peer.getRealName() : peer.getNickname());
                vo.setPeerAvatar(peer.getAvatar());
            }

            vo.setLastHouseId(s.getLastHouseId());
            // 可选：查房源 title，后面你想做我再给你加批量查 house
            // vo.setLastHouseTitle(...)

            vo.setLastMsgId(s.getLastMsgId());
            vo.setLastMsgType(s.getLastMsgType());
            vo.setLastMsgContent(s.getLastMsgContent());
            vo.setLastMsgSenderId(s.getLastMsgSenderId());
            vo.setLastMsgTime(s.getLastMsgTime());

            vo.setUnreadCount(amTenant ? s.getTenantUnreadCount() : s.getLandlordUnreadCount());

            list.add(vo);
        }

        // 4) nextCursorLastMsgId = 最后一条会话的 lastMsgId
        Long nextCursor = null;
        if (!rows.isEmpty()) {
            nextCursor = rows.get(rows.size() - 1).getLastMsgId();
        }

        ChatSessionListVO res = new ChatSessionListVO();
        res.setList(list);
        res.setHasMore(hasMore);
        res.setNextCursorLastMsgId(nextCursor);
        return res;
    }

    @Override
    public void hideSession(DeleteSessionDTO dto) {
        Long me = StpUtil.getLoginIdAsLong();
        Long sessionId = dto.getSessionId();

        ChatSession session = this.getById(sessionId);
        if (session == null || (session.getIsDeleted() != null && session.getIsDeleted() == 1)) {
            throw new BusinessException(ResultCode.PARAM_ERROR);
        }

        boolean amTenant = me.equals(session.getTenantId());
        boolean amLandlord = me.equals(session.getLandlordId());
        if (!amTenant && !amLandlord) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }

        // 仅隐藏自己侧 + 清自己未读
        if (amTenant) {
            this.lambdaUpdate()
                    .eq(ChatSession::getId, sessionId)
                    .set(ChatSession::getTenantDeleted, 1)
                    .set(ChatSession::getTenantUnreadCount, 0)
                    .update();
        } else {
            this.lambdaUpdate()
                    .eq(ChatSession::getId, sessionId)
                    .set(ChatSession::getLandlordDeleted, 1)
                    .set(ChatSession::getLandlordUnreadCount, 0)
                    .update();
        }
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public StartSessionVO startSession(Long houseId) {
        if (houseId == null) {
            throw new BusinessException(ResultCode.PARAM_FORMAT_ERROR);
        }

        // 1) 登录用户就是租客（租客端发起联系）
        Long tenantId = StpUtil.getLoginIdAsLong();

        // 2) 查房源 -> landlordId
        House house = houseService.getById(houseId);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }
        Long landlordId = house.getLandlordId();

        // 防止自己给自己发起会话
        if (tenantId.equals(landlordId)) {
            throw new BusinessException("不能与自己发布的房源进行聊天");
        }

        // 3) 模式B：按人唯一会话（tenant_id + landlord_id）
        ChatSession session = this.lambdaQuery()
                .eq(ChatSession::getTenantId, tenantId)
                .eq(ChatSession::getLandlordId, landlordId)
                .eq(ChatSession::getIsDeleted, (byte) 0)
                .one();

        // 4) 不存在则创建
        if (session == null) {
            session = new ChatSession();
            session.setTenantId(tenantId);
            session.setLandlordId(landlordId);

            // 默认上下文房源
            session.setLastHouseId(houseId);

            // 初始化字段（避免 null）
            session.setLastMsgId(0L);
            session.setLastMsgType(1);
            session.setTenantReadMsgId(0L);
            session.setLandlordReadMsgId(0L);
            session.setTenantUnreadCount(0);
            session.setLandlordUnreadCount(0);
            session.setTenantDeleted(0);
            session.setLandlordDeleted(0);
            session.setStatus(1);

            this.save(session);
        } else {
            // 5) 已存在：更新“最近房源上下文” & 如果租客端曾删除过会话则恢复
            boolean needUpdate = false;

            if (session.getLastHouseId() == null || !session.getLastHouseId().equals(houseId)) {
                session.setLastHouseId(houseId);
                needUpdate = true;
            }
            if (session.getTenantDeleted() != null && session.getTenantDeleted() == 1) {
                session.setTenantDeleted(0);
                needUpdate = true;
            }
            if (session.getStatus() != null && session.getStatus() == 0) {
                session.setStatus(1);
                needUpdate = true;
            }

            if (needUpdate) {
                this.updateById(session);
            }
        }

        // 6) 返回 VO
        StartSessionVO vo = new StartSessionVO();
        vo.setSessionId(session.getId());
        vo.setTenantId(session.getTenantId());
        vo.setLandlordId(session.getLandlordId());
        vo.setLastHouseId(session.getLastHouseId());
        return vo;
    }
}
