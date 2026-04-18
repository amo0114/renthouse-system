package com.snowvictor.renthousebackend.modules.ai.tools.confirm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PendingActionRendererTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void renderPendingIncludesAllFields() throws Exception {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("houseId", 1L);
        params.put("date", "2026-05-01");

        String json = PendingActionRenderer.renderPending(mapper, "createAppointment",
                params, "tok-xxx", null);

        JsonNode node = mapper.readTree(json);
        assertThat(node.get("status").asText()).isEqualTo("pending");
        assertThat(node.get("action").asText()).isEqualTo("createAppointment");
        assertThat(node.get("confirmToken").asText()).isEqualTo("tok-xxx");
        assertThat(node.get("params").get("houseId").asLong()).isEqualTo(1L);
        assertThat(node.get("message").asText()).contains("confirmToken");
    }

    @Test
    void renderOkIncludesResult() throws Exception {
        String json = PendingActionRenderer.renderOk(mapper, "cancelAppointment",
                Map.of("appointmentId", 9L, "status", "CANCELLED"));
        JsonNode node = mapper.readTree(json);
        assertThat(node.get("status").asText()).isEqualTo("ok");
        assertThat(node.get("result").get("appointmentId").asLong()).isEqualTo(9L);
    }
}
