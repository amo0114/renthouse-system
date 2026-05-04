package com.snowvictor.renthousebackend.modules.ai.stream;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SseEventSenderTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void textReturnsFalseAfterClientDisconnect() throws Exception {
        AtomicInteger sent = new AtomicInteger(0);
        SseEmitter emitter = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) throws IOException {
                sent.incrementAndGet();
                throw new IOException("client disconnected");
            }
        };
        SseEventSender sender = new SseEventSender(emitter, mapper, "m_test");

        boolean firstResult = sender.text("hello");
        boolean secondResult = sender.text("world");

        assertFalse(firstResult, "First send fails IOException → should return false");
        assertTrue(sender.isClosed(), "After IOException sender should be closed");
        assertFalse(secondResult, "Second send when closed → should return false");
        assertEquals(1, sent.get(), "Second send should not be attempted after close");
    }

    @Test
    void cardOnlyAddsToHistoryAfterSuccessfulSend() throws Exception {
        AtomicInteger sent = new AtomicInteger(0);
        SseEmitter emitter = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) throws IOException {
                sent.incrementAndGet();
                if (sent.get() > 1) throw new IOException("disconnect on second");
            }
        };
        SseEventSender sender = new SseEventSender(emitter, mapper, "m_test");

        sender.card(Map.of("houseId", 1));
        sender.card(Map.of("houseId", 2));

        assertEquals(1, sender.emittedCards().size(), "Only successfully sent card should be in history");
        assertEquals(1, ((Map<?, ?>) sender.emittedCards().get(0)).get("houseId"));
    }

    @Test
    void noopAcceptsAllOperations() {
        SseEventSender noop = SseEventSender.NOOP;
        assertTrue(noop.text("anything"));
        assertTrue(noop.card(Map.of()));
        assertFalse(noop.isClosed());
        assertEquals(0, noop.emittedCards().size());
        noop.error("ignored");
        noop.done();
    }

    @Test
    void terminalEventClosesSender() throws Exception {
        SseEmitter emitter = new SseEmitter() {
            @Override public void send(SseEventBuilder b) throws IOException {}
        };
        SseEventSender sender = new SseEventSender(emitter, mapper, "m_test");
        sender.done();
        assertTrue(sender.isClosed());
        assertFalse(sender.text("post-done text"), "text after done() should be no-op");
    }

    @Test
    void cardSerializationFailureMarksClosedAndSkipsSend() throws Exception {
        AtomicInteger sent = new AtomicInteger(0);
        SseEmitter emitter = new SseEmitter() {
            @Override public void send(SseEventBuilder builder) throws IOException {
                sent.incrementAndGet();
            }
        };
        // NOTE: Jackson 2.x — writeValueAsString is non-final and overridable.
        // If Jackson 3.x ever finals it, port this to Mockito (already on classpath via spring-boot-starter-test).
        ObjectMapper failingMapper = new ObjectMapper() {
            @Override
            public String writeValueAsString(Object value) throws JsonProcessingException {
                throw new JsonProcessingException("boom") {};
            }
        };
        SseEventSender sender = new SseEventSender(emitter, failingMapper, "m_test");

        boolean result = sender.card(Map.of("houseId", 1));

        assertFalse(result, "card() returns false when serialization fails");
        assertTrue(sender.isClosed(), "sender becomes closed after serialization failure");
        assertEquals(0, sender.emittedCards().size(), "no card recorded when serialization fails");
        assertEquals(0, sent.get(), "emitter.send must not be invoked when serialization fails");

        // subsequent text() must also return false (closed contract follows P10)
        assertFalse(sender.text("after-fail"), "text after serialization failure should be no-op");
        assertEquals(0, sent.get(), "still no emitter.send invocations after closed");
    }
}
