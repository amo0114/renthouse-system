package com.snowvictor.renthousebackend.modules.ai.stream;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.dto.AiStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * SSE 事件发送抽象层
 * <p>
 * 职责边界：序列化 AiStreamEvent、并发互斥发送、客户端断连吞掉、
 * 卡片缓冲（供历史持久化）、终态原子化（done/error 后拒绝后续 send）。
 * </p>
 * <p>
 * 线程安全：send 全部 synchronized；emittedCards 修改也在 synchronized 内。
 * </p>
 */
@Slf4j
public class SseEventSender {

    /** 同步场景占位实例（chat 用，不持有 emitter） */
    public static final SseEventSender NOOP = new SseEventSender(null, null, "noop") {
        @Override public boolean text(String c)   { return true;  }
        @Override public boolean card(Object d)   { return true;  }
        @Override public void error(String m)     {}
        @Override public void done()              {}
        @Override public boolean isClosed()       { return false; }
        @Override public List<Object> emittedCards() { return List.of(); }
    };

    private final SseEmitter emitter;
    private final ObjectMapper mapper;
    private final String messageId;
    private final List<Object> emittedCards = new ArrayList<>();
    private volatile boolean closed = false;

    public SseEventSender(SseEmitter emitter, ObjectMapper mapper, String messageId) {
        this.emitter = emitter;
        this.mapper = mapper;
        this.messageId = messageId;
    }

    /** @return false 表示流已关闭（断连或终态后），调用方应短路 */
    public boolean text(String chunk) { return send("text", chunk, false); }

    public boolean card(Object data) {
        boolean sent = send("card", data, false);
        if (sent) {
            synchronized (this) { emittedCards.add(data); }
        }
        return sent;
    }

    public void error(String msg) { send("error", msg, true); }
    public void done()            { send("done",  null, true); }

    public boolean isClosed() { return closed; }

    public synchronized List<Object> emittedCards() {
        return List.copyOf(emittedCards);
    }

    private synchronized boolean send(String type, Object data, boolean terminal) {
        if (closed) return false;
        String json;
        try {
            json = mapper.writeValueAsString(
                    new AiStreamEvent(messageId, type, data, System.currentTimeMillis()));
        } catch (JsonProcessingException e) {
            closed = true;
            log.error("SSE event serialization failed, type={}, messageId={}", type, messageId, e);
            return false;
        }
        try {
            emitter.send(SseEmitter.event().data(json));
            if (terminal) closed = true;
            return true;
        } catch (IOException e) {
            closed = true;
            log.debug("SSE client disconnected, messageId={}", messageId);
            return false;
        } catch (Exception e) {
            closed = true;
            log.error("SSE send failed, messageId={}", messageId, e);
            return false;
        }
    }
}
