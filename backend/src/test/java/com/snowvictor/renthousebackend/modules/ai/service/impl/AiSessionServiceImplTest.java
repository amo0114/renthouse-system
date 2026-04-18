package com.snowvictor.renthousebackend.modules.ai.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.modules.ai.memory.SessionTitleGenerator;
import com.snowvictor.renthousebackend.modules.ai.publisher.AiSessionArchivePublisher;
import com.snowvictor.renthousebackend.modules.ai.vo.AiMessagePageVO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiSessionServiceImplTest {

    @SuppressWarnings("unchecked")
    private static ObjectProvider<SessionTitleGenerator> noTitleProvider() {
        ObjectProvider<SessionTitleGenerator> p = mock(ObjectProvider.class);
        when(p.getIfAvailable()).thenReturn(null);
        return p;
    }

    @SuppressWarnings("unchecked")
    @Test
    void pageMessagesShouldPreferStoredMessageUidAndKeepLegacyFallbackStable() throws Exception {
        StringRedisTemplate stringRedisTemplate = mock(StringRedisTemplate.class);
        ListOperations<String, String> listOperations = mock(ListOperations.class);
        when(stringRedisTemplate.opsForList()).thenReturn(listOperations);

        ObjectMapper objectMapper = new ObjectMapper();
        AiSessionArchivePublisher publisher = mock(AiSessionArchivePublisher.class);
        AiSessionServiceImpl service = new AiSessionServiceImpl(stringRedisTemplate, objectMapper, publisher,
                noTitleProvider());

        long timestamp = 1710000000000L;
        Map<String, Object> storedUserMessage = new LinkedHashMap<>();
        storedUserMessage.put("type", "USER");
        storedUserMessage.put("content", "预算 5000");
        storedUserMessage.put("timestamp", timestamp);
        storedUserMessage.put("messageUid", "msg-user-1");
        String userJson = objectMapper.writeValueAsString(storedUserMessage);

        Map<String, Object> legacyAssistantMessage = new LinkedHashMap<>();
        legacyAssistantMessage.put("type", "ASSISTANT");
        legacyAssistantMessage.put("content", "这里是历史回复");
        String assistantJson = objectMapper.writeValueAsString(legacyAssistantMessage);

        String memoryKey = RedisKeyConstants.AI_CHAT_MEMORY + "7:sess_1";
        when(listOperations.size(memoryKey)).thenReturn(2L);
        when(listOperations.range(memoryKey, 0, 1)).thenReturn(List.of(userJson, assistantJson));

        AiMessagePageVO page = service.pageMessages(7L, "sess_1", 1, 20);

        assertThat(page.getList()).hasSize(2);
        assertThat(page.getList().get(0).getId()).isEqualTo("user_0_msg-user-1");
        assertThat(page.getList().get(0).getCreatedAt()).isEqualTo(timestamp);

        assertThat(page.getList().get(1).getId())
                .isEqualTo("assistant_1_" + Integer.toUnsignedString(assistantJson.hashCode()));
        assertThat(page.getList().get(1).getCreatedAt()).isNull();
    }
}
