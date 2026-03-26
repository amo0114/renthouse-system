package com.snowvictor.renthousebackend.common.ws.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.ws.session.WsSessionManager;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WsPushServiceImplTest {

    @Test
    void pushToUserOrThrowShouldThrowWhenAllOpenSessionsFail() throws IOException {
        WsSessionManager wsSessionManager = mock(WsSessionManager.class);
        WebSocketSession session = mock(WebSocketSession.class);
        when(wsSessionManager.getSessions(7L)).thenReturn(Set.of(session));
        when(session.isOpen()).thenReturn(true);
        doThrow(new IOException("boom")).when(session).sendMessage(any(TextMessage.class));

        WsPushServiceImpl service = new WsPushServiceImpl(wsSessionManager, new ObjectMapper());

        assertThatThrownBy(() -> service.pushToUserOrThrow(7L, "SYS_MESSAGE", Collections.singletonMap("id", 1L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WebSocket 推送失败");
    }

    @Test
    void pushToUserOrThrowShouldIgnoreOfflineUsers() {
        WsSessionManager wsSessionManager = mock(WsSessionManager.class);
        when(wsSessionManager.getSessions(7L)).thenReturn(Set.of());

        WsPushServiceImpl service = new WsPushServiceImpl(wsSessionManager, new ObjectMapper());

        assertThatCode(() -> service.pushToUserOrThrow(7L, "SYS_MESSAGE", Collections.singletonMap("id", 1L)))
                .doesNotThrowAnyException();
    }

    @Test
    void pushToUserShouldReturnTrueWhenAtLeastOneSessionReceivesMessage() throws IOException {
        WsSessionManager wsSessionManager = mock(WsSessionManager.class);
        WebSocketSession successSession = mock(WebSocketSession.class);
        WebSocketSession failedSession = mock(WebSocketSession.class);
        when(wsSessionManager.getSessions(9L)).thenReturn(Set.of(successSession, failedSession));
        when(successSession.isOpen()).thenReturn(true);
        when(failedSession.isOpen()).thenReturn(true);
        doThrow(new IOException("boom")).when(failedSession).sendMessage(any(TextMessage.class));

        WsPushServiceImpl service = new WsPushServiceImpl(wsSessionManager, new ObjectMapper());

        boolean delivered = service.pushToUser(9L, "SYS_MESSAGE", Collections.singletonMap("id", 2L));

        assertThat(delivered).isTrue();
        verify(successSession).sendMessage(any(TextMessage.class));
        verify(failedSession).sendMessage(any(TextMessage.class));
    }
}
