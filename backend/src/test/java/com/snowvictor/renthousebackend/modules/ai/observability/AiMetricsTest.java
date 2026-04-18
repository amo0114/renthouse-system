package com.snowvictor.renthousebackend.modules.ai.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

class AiMetricsTest {

    private MeterRegistry registry;
    private AiMetrics metrics;

    @BeforeEach
    void setUp() throws Exception {
        registry = new SimpleMeterRegistry();
        metrics = new AiMetrics(registry);
        Method init = AiMetrics.class.getDeclaredMethod("init");
        init.setAccessible(true);
        init.invoke(metrics);
    }

    @Test
    void incRequest_tags_role_model_status() {
        metrics.incRequest("tenant", "deepseek-v3.2", "success");
        metrics.incRequest("tenant", "deepseek-v3.2", "success");
        metrics.incRequest("landlord", "deepseek-v3.2", "error");

        Counter success = registry.find("ai.request.count")
                .tag("role", "tenant")
                .tag("model", "deepseek-v3.2")
                .tag("status", "success")
                .counter();
        assertThat(success).isNotNull();
        assertThat(success.count()).isEqualTo(2d);

        Counter error = registry.find("ai.request.count")
                .tag("role", "landlord")
                .tag("status", "error")
                .counter();
        assertThat(error).isNotNull();
        assertThat(error.count()).isEqualTo(1d);
    }

    @Test
    void incTokens_tagsModel_skipsNonPositive() {
        metrics.incTokens("input", "deepseek-v3.2", 120L);
        metrics.incTokens("output", "deepseek-v3.2", 80L);
        metrics.incTokens("input", "deepseek-v3.2", 0L);

        Counter input = registry.find("ai.tokens.total")
                .tag("type", "input")
                .tag("model", "deepseek-v3.2")
                .counter();
        assertThat(input).isNotNull();
        assertThat(input.count()).isEqualTo(120d);

        Counter output = registry.find("ai.tokens.total")
                .tag("type", "output")
                .counter();
        assertThat(output.count()).isEqualTo(80d);
    }

    @Test
    void firstTokenLatency_registersTimer() {
        metrics.recordFirstTokenLatency(1_500_000_000L);
        Timer timer = registry.find("ai.first_token_latency").timer();
        assertThat(timer).isNotNull();
        assertThat(timer.count()).isEqualTo(1L);
        assertThat(timer.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS)).isGreaterThanOrEqualTo(1500d);
    }

    @Test
    void nullTag_fallsBackToUnknown() {
        metrics.incRequest(null, null, null);
        Counter c = registry.find("ai.request.count")
                .tag("role", "unknown")
                .tag("model", "unknown")
                .tag("status", "unknown")
                .counter();
        assertThat(c).isNotNull();
        assertThat(c.count()).isEqualTo(1d);
    }

    @Test
    void toolCallAndModerationAndQuotaMetrics() {
        metrics.incToolCall("searchHouses", true);
        metrics.incToolCall("searchHouses", false);
        metrics.incModerationBlock("SENSITIVE", "INPUT");
        metrics.incQuotaRejected("qps");

        assertThat(registry.find("ai.tool.call").tag("name", "searchHouses").tag("success", "true").counter().count())
                .isEqualTo(1d);
        assertThat(registry.find("ai.tool.call").tag("name", "searchHouses").tag("success", "false").counter().count())
                .isEqualTo(1d);
        assertThat(registry.find("ai.moderation.block").tag("rule", "SENSITIVE").tag("scene", "INPUT").counter().count())
                .isEqualTo(1d);
        assertThat(registry.find("ai.quota.rejected").tag("reason", "qps").counter().count())
                .isEqualTo(1d);
    }
}
