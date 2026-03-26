package com.snowvictor.renthousebackend.common.ws.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.common.ws.session.WsSessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WsPushServiceImpl implements WsPushService {


    private final WsSessionManager wsSessionManager;

    private final ObjectMapper objectMapper;

    @Override
    public void pushToUser(Long userId, Object payload) {
        pushToUser(userId, "SYS_MESSAGE", payload);
    }

    @Override
    public boolean pushToUser(Long userId, String type, Object payload) {
        return pushInternal(userId, type, payload, false);
    }

    @Override
    public void pushToUserOrThrow(Long userId, String type, Object payload) {
        pushInternal(userId, type, payload, true);
    }

    private boolean pushInternal(Long userId, String type, Object payload, boolean throwOnFailure) {
        if (userId == null) {
            return false;
        }

        String text;
        try {
            text = buildPayload(type, payload);
        } catch (Exception e) {
            if (throwOnFailure) {
                throw new IllegalStateException("WebSocket 消息序列化失败", e);
            }
            return false;
        }

        TextMessage tm = new TextMessage(text);
        List<WebSocketSession> openSessions = new ArrayList<>();
        for (WebSocketSession session : wsSessionManager.getSessions(userId)) {
            if (session != null && session.isOpen()) {
                openSessions.add(session);
            }
        }
        if (openSessions.isEmpty()) {
            return false;
        }

        boolean delivered = false;
        RuntimeException lastFailure = null;
        for (WebSocketSession s : openSessions) {
            try {
                s.sendMessage(tm);
                delivered = true;
            } catch (Exception e) {
                lastFailure = new IllegalStateException("WebSocket 推送失败: userId=" + userId, e);
            }
        }

        if (throwOnFailure && !delivered && lastFailure != null) {
            throw lastFailure;
        }
        return delivered;
    }

    private String buildPayload(String type, Object payload) throws Exception {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", type);
        msg.put("data", payload);
        msg.put("ts", System.currentTimeMillis());
        return objectMapper.writeValueAsString(msg);
    }
}
