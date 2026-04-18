package com.snowvictor.renthousebackend.modules.ai.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.data.redis.core.HashOperations;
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

class SessionTitleGeneratorTest {

    private StringRedisTemplate redis;
    private ListOperations<String, String> listOps;
    private ValueOperations<String, String> valueOps;
    private HashOperations<String, Object, Object> hashOps;
    private ChatModel chatModel;
    private MemoryCompactionProperties props;
    private SessionTitleGenerator generator;

    @SuppressWarnings({"unchecked", "rawtypes"})
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        listOps = mock(ListOperations.class);
        valueOps = mock(ValueOperations.class);
        hashOps = mock(HashOperations.class);
        when(redis.opsForList()).thenReturn(listOps);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.opsForHash()).thenReturn((HashOperations) hashOps);

        chatModel = mock(ChatModel.class);
        props = new MemoryCompactionProperties();
        props.setTitleEnabled(true);
        props.setTitleTriggerSize(6);
        props.setTitleMaxLength(15);

        generator = new SessionTitleGenerator(redis, new ObjectMapper(), chatModel, props);
    }

    @Test
    void generateWritesTitleWhenAllConditionsMet() {
        String sessionKey = "rent:ai:chat:session:1:s";
        when(redis.hasKey(sessionKey)).thenReturn(Boolean.TRUE);
        when(hashOps.get(sessionKey, "title")).thenReturn("新会话");
        when(listOps.size("rent:ai:chat:memory:1:s")).thenReturn(6L);
        when(valueOps.setIfAbsent(any(), any(), any(Duration.class))).thenReturn(Boolean.TRUE);
        when(listOps.range("rent:ai:chat:memory:1:s", 0L, 5L)).thenReturn(List.of(
                "{\"type\":\"USER\",\"content\":\"想租两居\"}",
                "{\"type\":\"ASSISTANT\",\"content\":\"预算多少\"}"
        ));
        when(chatModel.call(any(Prompt.class))).thenReturn(mockResp(" 两居咨询 "));

        generator.generate(1L, "s");

        verify(hashOps).put(sessionKey, "title", "两居咨询");
    }

    @Test
    void skippedWhenCustomTitleExists() {
        String sessionKey = "rent:ai:chat:session:1:s";
        when(redis.hasKey(sessionKey)).thenReturn(Boolean.TRUE);
        when(hashOps.get(sessionKey, "title")).thenReturn("用户手动命名");

        generator.generate(1L, "s");

        verify(chatModel, never()).call(any(Prompt.class));
        verify(hashOps, never()).put(eq(sessionKey), eq("title"), any());
    }

    @Test
    void skippedBelowTrigger() {
        String sessionKey = "rent:ai:chat:session:1:s";
        when(redis.hasKey(sessionKey)).thenReturn(Boolean.TRUE);
        when(hashOps.get(sessionKey, "title")).thenReturn("新会话");
        when(listOps.size("rent:ai:chat:memory:1:s")).thenReturn(3L);

        generator.generate(1L, "s");

        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void disabledShortCircuits() {
        props.setTitleEnabled(false);
        generator.maybeGenerateAsync(1L, "s");
        verify(redis, never()).opsForList();
        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void normalize_stripsDelimitersAndTruncates() {
        assertThat(SessionTitleGenerator.normalize("《好问题》", 15)).isEqualTo("好问题");
        assertThat(SessionTitleGenerator.normalize("  “ 关于租金  ”\n", 15)).isEqualTo("关于租金");
        assertThat(SessionTitleGenerator.normalize("abcdefghijklmnopqrst", 5)).isEqualTo("abcde");
    }

    private static ChatResponse mockResp(String text) {
        AssistantMessage msg = new AssistantMessage(text);
        return ChatResponse.builder().generations(List.of(new Generation(msg))).build();
    }
}
