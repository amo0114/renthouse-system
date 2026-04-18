package com.snowvictor.renthousebackend.modules.ai.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.dto.AiMessagePersistDTO;
import com.snowvictor.renthousebackend.modules.ai.publisher.AiMessageArchivePublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisChatMemoryTest {

    @SuppressWarnings("unchecked")
    private ObjectProvider<RollingSummarizer> emptyProvider() {
        ObjectProvider<RollingSummarizer> p = mock(ObjectProvider.class);
        when(p.getIfAvailable()).thenReturn(null);
        return p;
    }

    @SuppressWarnings("unchecked")
    @Test
    void addShouldPersistTimestampAndReuseMessageUidForArchive() throws Exception {
        StringRedisTemplate stringRedisTemplate = mock(StringRedisTemplate.class);
        ListOperations<String, String> listOperations = mock(ListOperations.class);
        when(stringRedisTemplate.opsForList()).thenReturn(listOperations);

        AiMessageArchivePublisher publisher = mock(AiMessageArchivePublisher.class);
        ObjectMapper objectMapper = new ObjectMapper();
        RedisChatMemory redisChatMemory = new RedisChatMemory(
                stringRedisTemplate, objectMapper, publisher, emptyProvider());

        redisChatMemory.add("12:session_1", List.of(new UserMessage("你好")));

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(listOperations).rightPush(eq("rent:ai:chat:memory:12:session_1"), jsonCaptor.capture());

        Map<String, Object> payload = objectMapper.readValue(jsonCaptor.getValue(), Map.class);
        assertThat(payload)
                .containsEntry("type", "USER")
                .containsEntry("content", "你好")
                .containsKey("timestamp")
                .containsKey("messageUid");

        assertThat(payload.get("timestamp")).isInstanceOf(Number.class);
        assertThat(String.valueOf(payload.get("messageUid"))).isNotBlank();

        ArgumentCaptor<AiMessagePersistDTO> dtoCaptor = ArgumentCaptor.forClass(AiMessagePersistDTO.class);
        verify(publisher).publish(dtoCaptor.capture());

        AiMessagePersistDTO dto = dtoCaptor.getValue();
        assertThat(dto.getUserId()).isEqualTo(12L);
        assertThat(dto.getSessionId()).isEqualTo("session_1");
        assertThat(dto.getRole()).isEqualTo("USER");
        assertThat(dto.getContent()).isEqualTo("你好");
        assertThat(dto.getMessageUid()).isEqualTo(String.valueOf(payload.get("messageUid")));
    }

    @SuppressWarnings("unchecked")
    @Test
    void getShouldPrependRollingSummaryWhenPresent() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ListOperations<String, String> listOps = mock(ListOperations.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redis.opsForList()).thenReturn(listOps);
        when(redis.opsForValue()).thenReturn(valueOps);

        when(listOps.size("rent:ai:chat:memory:1:s")).thenReturn(2L);
        when(listOps.range(eq("rent:ai:chat:memory:1:s"), eq(0L), eq(-1L)))
                .thenReturn(List.of(
                        "{\"type\":\"USER\",\"content\":\"最新问题\"}",
                        "{\"type\":\"ASSISTANT\",\"content\":\"最新回答\"}"
                ));
        when(valueOps.get("rent:ai:chat:summary:1:s")).thenReturn("用户之前咨询过南向两居的预算。");

        RedisChatMemory memory = new RedisChatMemory(redis, new ObjectMapper(),
                mock(AiMessageArchivePublisher.class), emptyProvider());

        List<Message> messages = memory.get("1:s");
        assertThat(messages).hasSize(3);
        assertThat(messages.get(0).getMessageType()).isEqualTo(MessageType.SYSTEM);
        assertThat(messages.get(0).getText()).contains("用户之前咨询过南向两居的预算。");
        assertThat(messages.get(1).getMessageType()).isEqualTo(MessageType.USER);
        assertThat(messages.get(2).getMessageType()).isEqualTo(MessageType.ASSISTANT);
    }

    @SuppressWarnings("unchecked")
    @Test
    void addShouldTriggerRollingSummarizerWhenProviderHasBean() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ListOperations<String, String> listOps = mock(ListOperations.class);
        when(redis.opsForList()).thenReturn(listOps);

        RollingSummarizer summarizer = mock(RollingSummarizer.class);
        ObjectProvider<RollingSummarizer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(summarizer);

        RedisChatMemory memory = new RedisChatMemory(redis, new ObjectMapper(),
                mock(AiMessageArchivePublisher.class), provider);
        memory.add("9:s", List.of(new UserMessage("hello")));

        verify(summarizer, times(1)).maybeCompactAsync("9:s");
    }

    @SuppressWarnings("unchecked")
    @Test
    void clearShouldDropBothMemoryAndSummaryKeys() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        RedisChatMemory memory = new RedisChatMemory(redis, new ObjectMapper(),
                mock(AiMessageArchivePublisher.class), emptyProvider());

        memory.clear("7:s");

        verify(redis).delete("rent:ai:chat:memory:7:s");
        verify(redis).delete("rent:ai:chat:summary:7:s");
    }
}
