package com.snowvictor.renthousebackend.modules.ai.observability;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AiMdcContextTest {

    @AfterEach
    void cleanup() {
        MDC.clear();
    }

    @Test
    void putAndSnapshotAndClear() {
        AiMdcContext.put("tr-1", 42L, "sess-1", "tenant");

        Map<String, String> snap = AiMdcContext.snapshot();
        assertThat(snap)
                .containsEntry(AiMdcContext.KEY_TRACE_ID, "tr-1")
                .containsEntry(AiMdcContext.KEY_USER_ID, "42")
                .containsEntry(AiMdcContext.KEY_SESSION_ID, "sess-1")
                .containsEntry(AiMdcContext.KEY_ROLE, "tenant");

        AiMdcContext.clear();
        assertThat(MDC.get(AiMdcContext.KEY_TRACE_ID)).isNull();
        assertThat(MDC.get(AiMdcContext.KEY_USER_ID)).isNull();
        assertThat(MDC.get(AiMdcContext.KEY_SESSION_ID)).isNull();
        assertThat(MDC.get(AiMdcContext.KEY_ROLE)).isNull();
    }

    @Test
    void restore_overwritesCurrent() {
        AiMdcContext.put("tr-A", 1L, "sess-A", "tenant");
        Map<String, String> snap = AiMdcContext.snapshot();

        AiMdcContext.clear();
        AiMdcContext.put("tr-B", 2L, "sess-B", "landlord");
        AiMdcContext.restore(snap);

        assertThat(MDC.get(AiMdcContext.KEY_TRACE_ID)).isEqualTo("tr-A");
        assertThat(MDC.get(AiMdcContext.KEY_USER_ID)).isEqualTo("1");
        assertThat(MDC.get(AiMdcContext.KEY_ROLE)).isEqualTo("tenant");
    }

    @Test
    void newTraceId_isNonEmpty() {
        String id = AiMdcContext.newTraceId();
        assertThat(id).hasSize(16).matches("[0-9a-f]+");
    }
}
