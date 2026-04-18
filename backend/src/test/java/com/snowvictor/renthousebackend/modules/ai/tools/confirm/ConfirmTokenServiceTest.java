package com.snowvictor.renthousebackend.modules.ai.tools.confirm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfirmTokenServiceTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private ObjectMapper objectMapper;
    private ConfirmTokenService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        objectMapper = new ObjectMapper();
        service = new ConfirmTokenService(redis, objectMapper);
    }

    @Test
    void issueWritesKeyWithUserNamespaceAndTtl() {
        String token = service.issue(42L, "createAppointment", Map.of("houseId", 7L));

        assertThat(token).hasSize(16);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);
        verify(valueOps).set(keyCaptor.capture(), jsonCaptor.capture(), ttlCaptor.capture());

        assertThat(keyCaptor.getValue()).isEqualTo("rent:ai:confirm:42:" + token);
        assertThat(jsonCaptor.getValue()).contains("createAppointment").contains("\"userId\":42");
        assertThat(ttlCaptor.getValue()).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void issueRejectsNullUserIdOrAction() {
        assertThatThrownBy(() -> service.issue(null, "a", Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.issue(1L, null, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.issue(1L, "", Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void consumeReturnsActionAndDeletesKey() throws Exception {
        Map<String, Object> payload = Map.of(
                "action", "createAppointment",
                "userId", 42L,
                "params", Map.of("houseId", 7),
                "createdAt", 1_700_000_000_000L
        );
        String json = objectMapper.writeValueAsString(payload);
        when(valueOps.get("rent:ai:confirm:42:abc")).thenReturn(json);

        PendingAction pending = service.consume(42L, "abc");

        assertThat(pending).isNotNull();
        assertThat(pending.action()).isEqualTo("createAppointment");
        assertThat(pending.userId()).isEqualTo(42L);
        assertThat(pending.params()).containsEntry("houseId", 7);
        assertThat(pending.createdAt()).isEqualTo(1_700_000_000_000L);
        verify(redis).delete("rent:ai:confirm:42:abc");
    }

    @Test
    void consumeReturnsNullWhenKeyMissing() {
        when(valueOps.get(any())).thenReturn(null);
        assertThat(service.consume(42L, "missing")).isNull();
        verify(redis, never()).delete(any(String.class));
    }

    @Test
    void consumeReturnsNullOnUserIdMismatch() throws Exception {
        Map<String, Object> payload = Map.of(
                "action", "createAppointment",
                "userId", 42L,
                "params", Map.of(),
                "createdAt", 1L
        );
        when(valueOps.get("rent:ai:confirm:99:abc"))
                .thenReturn(objectMapper.writeValueAsString(payload));

        assertThat(service.consume(99L, "abc")).isNull();
        verify(redis).delete("rent:ai:confirm:99:abc");
    }

    @Test
    void consumeReturnsNullForBlankInputs() {
        assertThat(service.consume(null, "abc")).isNull();
        assertThat(service.consume(1L, null)).isNull();
        assertThat(service.consume(1L, "")).isNull();
        verify(valueOps, never()).get(eq("anything"));
    }
}
