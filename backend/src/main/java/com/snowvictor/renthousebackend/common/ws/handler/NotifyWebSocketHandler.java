package com.snowvictor.renthousebackend.common.ws.handler;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.ws.service.WsPushService;
import com.snowvictor.renthousebackend.common.ws.session.WsSessionManager;
import com.snowvictor.renthousebackend.modules.chat.service.ChatMessageService;
import com.snowvictor.renthousebackend.modules.chat.vo.ChatMessageItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * WebSocket 实时通知处理器
 * 负责处理客户端连接、身份校验、会话管理以及离线消息补发
 */
@Component
@RequiredArgsConstructor
public class NotifyWebSocketHandler extends TextWebSocketHandler {

    private final WsSessionManager wsSessionManager;
    private final ChatMessageService chatMessageService;
    private final WsPushService wsPushService;

    /**
     * WebSocket 连接建立后的回调
     * 1. 验证用户身份
     * 2. 绑定用户 ID 与会话
     * 3. 补发离线期间的消息
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // 从连接 URL 中解析用户 ID
        Long userId = resolveUserId(session);

        if (userId == null) {
            // 身份校验失败，直接关闭连接，状态码 403 (Not Acceptable)
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("unauthorized"));
            return;
        }

        // 将用户 ID 存入会话属性，方便断开连接时读取
        session.getAttributes().put("userId", userId);

        // 将当前连接注册到全局 Session 管理器中
        wsSessionManager.add(userId, session);

        // 触发离线消息推送
        pushOfflineMessages(userId);
    }

    /**
     * WebSocket 连接关闭后的回调
     * 1. 从管理器中移除会话，释放资源
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = (Long) session.getAttributes().get("userId");
        if (userId != null) {
            wsSessionManager.remove(userId, session);
        }
    }

    /**
     * 从 WebSocket 连接请求中解析用户身份
     * 预期的 URL 格式: ws://ip:port/ws?token=xxx
     */
    private Long resolveUserId(WebSocketSession session) {
        // 1) 获取 URL 中的 Query 参数 (如 token=...)
        String query = session.getUri() != null ? session.getUri().getQuery() : null;
        String token = getQueryParam(query, "token");

        if (token == null || token.isBlank()) return null;

        // 2) 使用 Sa-Token 框架校验 Token 并换取 LoginId
        try {
            // 通过 token 获取对应的账号 ID 并转为 Long
            Object loginId = StpUtil.getLoginIdByToken(token);
            return Long.valueOf(loginId.toString());
        } catch (Exception e) {
            // 解析失败（Token 过期、伪造等）
            return null;
        }
    }

    /**
     * 工具方法：从 Query String 中提取指定参数的值
     */
    private String getQueryParam(String query, String key) {
        if (query == null) return null;
        for (String kv : query.split("&")) {
            String[] arr = kv.split("=");
            if (arr.length == 2 && key.equals(arr[0])) {
                // 进行 URL 解码，防止特殊字符乱码
                return URLDecoder.decode(arr[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    /**
     * 离线消息处理逻辑：
     * 用户上线后，自动拉取数据库中的未读消息并推送到前端
     */
    private void pushOfflineMessages(Long userId) {
        // 1. 从数据库查询未读消息列表（限制读取最新 50 条，防止 OOM）
        List<ChatMessageItemVO> messages = chatMessageService.listUnreadForUser(userId, 50);
        if (messages.isEmpty()) {
            return;
        }

        // 2. 封装推送载荷
        Map<String, Object> payload = new HashMap<>();
        payload.put("messages", messages);

        // 3. 执行推送：类型为 CHAT_OFFLINE
        boolean delivered = wsPushService.pushToUser(userId, "CHAT_OFFLINE", payload);

        // 4. 如果推送成功（即前端已接收），则将这些消息在数据库中标记为已送达/已读
        if (delivered) {
            List<Long> ids = new ArrayList<>(messages.size());
            for (ChatMessageItemVO msg : messages) {
                ids.add(msg.getId());
            }
            chatMessageService.markDelivered(ids);
        }
    }
}