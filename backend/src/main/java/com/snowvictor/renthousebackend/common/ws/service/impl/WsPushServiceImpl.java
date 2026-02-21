package com.snowvictor.renthousebackend.common.ws.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.common.ws.session.WsSessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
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
        if (userId == null) return false;

        String text;
        try {
            // 统一封装一层，前端更好处理
            Map<String, Object> msg = new HashMap<>();
            msg.put("type", type);
            msg.put("data", payload);
            msg.put("ts", System.currentTimeMillis());
            text = objectMapper.writeValueAsString(msg);
        } catch (Exception e) {
            // 序列化失败直接退出
            return false;
        }

        TextMessage tm = new TextMessage(text);
        boolean delivered = false;
        for (WebSocketSession s : wsSessionManager.getSessions(userId)) {
            try {
                if (s.isOpen()) {
                    s.sendMessage(tm);
                    delivered = true;
                }
            } catch (Exception ignore) {
                // 失败不抛异常：不要影响业务
            }
        }
        return delivered;
    }
}
