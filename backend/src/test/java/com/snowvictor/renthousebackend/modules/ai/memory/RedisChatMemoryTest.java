package com.snowvictor.renthousebackend.modules.ai.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.dto.AiMessagePersistDTO;
import com.snowvictor.renthousebackend.modules.ai.publisher.AiMessageArchivePublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisChatMemoryTest {

    @SuppressWarnings("unchecked")
    @Test
    void addShouldPersistTimestampAndReuseMessageUidForArchive() throws Exception {
        StringRedisTemplate stringRedisTemplate = mock(StringRedisTemplate.class);
        ListOperations<String, String> listOperations = mock(ListOperations.class);
        when(stringRedisTemplate.opsForList()).thenReturn(listOperations);

        AiMessageArchivePublisher publisher = mock(AiMessageArchivePublisher.class);
        ObjectMapper objectMapper = new ObjectMapper();
        RedisChatMemory redisChatMemory = new RedisChatMemory(stringRedisTemplate, objectMapper, publisher);

        redisChatMemory.add("12:session_1", List.of(new UserMessage("你好")));

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(listOperations).rightPush(eq("rent:ai:chat:memory:12:session_1"), jsonCaptor.capture());

        @SuppressWarnings("unchecked")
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
}
