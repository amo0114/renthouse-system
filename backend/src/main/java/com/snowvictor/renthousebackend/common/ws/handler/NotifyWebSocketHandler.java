package com.snowvictor.renthousebackend.common.ws.handler;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.common.ws.session.WsSessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class NotifyWebSocketHandler extends TextWebSocketHandler {


    private final WsSessionManager wsSessionManager;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = resolveUserId(session);
        if (userId == null) {
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("unauthorized"));
            return;
        }
        session.getAttributes().put("userId", userId);
        wsSessionManager.add(userId, session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = (Long) session.getAttributes().get("userId");
        wsSessionManager.remove(userId, session);
    }

    private Long resolveUserId(WebSocketSession session) {
        // 1) 从 query param 取 token
        String query = session.getUri() != null ? session.getUri().getQuery() : null;
        String token = getQueryParam(query, "token");
        if (token == null || token.isBlank()) return null;

        // 2) 用 Sa-Token 校验（按你项目实际工具类/写法改）
        try {
            // 示例：如果你有 Sa-Token 的 StpUtil（你项目里可能叫 StpUtil）
            // StpUtil.checkLoginByToken(token);
            // Object loginId = StpUtil.getLoginIdByToken(token);
            // return Long.valueOf(loginId.toString());
            // 如果你项目已有自定义 UserContext/Token 工具：在这里换成你的解析方式
            return Long.valueOf(StpUtil.getLoginIdByToken(token).toString());
        } catch (Exception e) {
            return null;
        }
    }

    private String getQueryParam(String query, String key) {
        if (query == null) return null;
        for (String kv : query.split("&")) {
            String[] arr = kv.split("=");
            if (arr.length == 2 && key.equals(arr[0])) return URLDecoder.decode(arr[1], StandardCharsets.UTF_8);
        }
        return null;
    }
}
