package com.snowvictor.renthousebackend.common.ws.session;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class WsSessionManager {

    private final ConcurrentHashMap<Long, CopyOnWriteArraySet<WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    public void add(Long userId, WebSocketSession session) {
        userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(session);
    }

    public void remove(Long userId, WebSocketSession session) {
        if (userId == null) return;
        CopyOnWriteArraySet<WebSocketSession> set = userSessions.get(userId);
        if (set == null) return;
        set.remove(session);
        if (set.isEmpty()) userSessions.remove(userId);
    }

    public Set<WebSocketSession> getSessions(Long userId) {
        return userSessions.getOrDefault(userId, new CopyOnWriteArraySet<>());
    }

    public boolean isOnline(Long userId) {
        return !getSessions(userId).isEmpty();
    }
}
