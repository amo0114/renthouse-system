package com.snowvictor.renthousebackend.modules.ai.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RollingSummarizerTest {

    private StringRedisTemplate redis;
    private ListOperations<String, String> listOps;
    private ValueOperations<String, String> valueOps;
    private ChatModel chatModel;
    private MemoryCompactionProperties props;
    private RollingSummarizer summarizer;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        listOps = mock(ListOperations.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForList()).thenReturn(listOps);
        when(redis.opsForValue()).thenReturn(valueOps);

        chatModel = mock(ChatModel.class);
        props = new MemoryCompactionProperties();
        props.setCompactionEnabled(true);
        props.setCompactTriggerSize(20);
        props.setCompactBatchSize(10);
        props.setKeepRecent(10);

        summarizer = new RollingSummarizer(redis, new ObjectMapper(), chatModel, props);
    }

    @Test
    void skipWhenBelowTrigger() {
        when(listOps.size("rent:ai:chat:memory:5:s")).thenReturn(10L);

        summarizer.compact("5:s");

        verify(chatModel, never()).call(any(Prompt.class));
        verify(valueOps, never()).set(any(), any(), any(Duration.class));
    }

    @Test
    void compactTrimsAndStoresSummary() {
        String key = "rent:ai:chat:memory:5:s";
        when(listOps.size(key)).thenReturn(30L);
        when(valueOps.setIfAbsent(eq("rent:ai:chat:summary:lock:5:s"), any(), any(Duration.class)))
                .thenReturn(Boolean.TRUE);
        List<String> oldest = List.of(
                "{\"type\":\"USER\",\"content\":\"之前问1\"}",
                "{\"type\":\"ASSISTANT\",\"content\":\"之前答1\"}"
        );
        when(listOps.range(eq(key), eq(0L), eq(9L))).thenReturn(oldest);
        when(chatModel.call(any(Prompt.class))).thenReturn(mockChatResponse("用户问了1号问题并得到回答。"));

        summarizer.compact("5:s");

        verify(valueOps).set(eq("rent:ai:chat:summary:5:s"), eq("用户问了1号问题并得到回答。"), any(Duration.class));
        verify(listOps).trim(eq(key), eq(10L), eq(-1L));
        verify(redis).delete("rent:ai:chat:summary:lock:5:s");
    }

    @Test
    void compactMergesWithExistingSummary() {
        when(listOps.size(any())).thenReturn(30L);
        when(valueOps.setIfAbsent(any(), any(), any(Duration.class))).thenReturn(Boolean.TRUE);
        when(listOps.range(any(), eq(0L), eq(9L))).thenReturn(List.of(
                "{\"type\":\"USER\",\"content\":\"q\"}"
        ));
        when(chatModel.call(any(Prompt.class))).thenReturn(mockChatResponse("第二次摘要"));
        when(valueOps.get("rent:ai:chat:summary:9:s")).thenReturn("第一次摘要");

        summarizer.compact("9:s");

        verify(valueOps).set(eq("rent:ai:chat:summary:9:s"),
                eq("第一次摘要\n\n---\n\n第二次摘要"), any(Duration.class));
    }

    @Test
    void compactSkippedWhenLockHeld() {
        when(listOps.size(any())).thenReturn(30L);
        when(valueOps.setIfAbsent(any(), any(), any(Duration.class))).thenReturn(Boolean.FALSE);

        summarizer.compact("5:s");

        verify(chatModel, never()).call(any(Prompt.class));
        verify(listOps, never()).trim(any(), eq(0L), eq(9L));
    }

    @Test
    void compactDisabledShortCircuits() {
        props.setCompactionEnabled(false);

        summarizer.maybeCompactAsync("5:s");

        verify(redis, never()).opsForList();
        verify(chatModel, never()).call(any(Prompt.class));
    }

    private static ChatResponse mockChatResponse(String text) {
        AssistantMessage msg = new AssistantMessage(text);
        return ChatResponse.builder().generations(List.of(new Generation(msg))).build();
    }
}
