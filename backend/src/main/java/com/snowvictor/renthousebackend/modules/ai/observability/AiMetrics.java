package com.snowvictor.renthousebackend.modules.ai.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * AI 链路 Micrometer 指标。
 * <p>
 * 指标集（与 {@code docs/ai-module-enhancement-task-book.md §1.4} 对齐）：
 * <ul>
 *   <li>{@code ai.request.count{role,model,status}} — 请求总量</li>
 *   <li>{@code ai.tokens.total{type,model}} — Token 累计</li>
 *   <li>{@code ai.first_token_latency{percentile}} — 流式首 Token 延迟 Timer，发布 P50/P95/P99 + histogram</li>
 *   <li>{@code ai.tool.call{name,success}} — Tool 调用计数</li>
 *   <li>{@code ai.moderation.block{rule,scene}} — 拦截次数</li>
 *   <li>{@code ai.quota.rejected{reason}} — 额度/限流拒绝次数</li>
 * </ul>
 * 通过 {@code /actuator/prometheus} 暴露（需 {@code micrometer-registry-prometheus} 依赖）。
 */
@Component
@RequiredArgsConstructor
public class AiMetrics {

    private static final String UNKNOWN = "unknown";

    private final MeterRegistry registry;

    private Timer firstTokenLatency;

    @PostConstruct
    void init() {
        firstTokenLatency = Timer.builder("ai.first_token_latency")
                .description("Streaming first-token latency")
                .publishPercentiles(0.5, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry);
    }

    public void incRequest(String role, String model, String status) {
        Counter.builder("ai.request.count")
                .tag("role", safeTag(role))
                .tag("model", safeTag(model))
                .tag("status", safeTag(status))
                .register(registry)
                .increment();
    }

    public void incTokens(String type, String model, long amount) {
        if (amount <= 0) return;
        Counter.builder("ai.tokens.total")
                .tag("type", safeTag(type))
                .tag("model", safeTag(model))
                .register(registry)
                .increment(amount);
    }

    public void recordFirstTokenLatency(long nanos) {
        firstTokenLatency.record(Duration.ofNanos(nanos));
    }

    public void incToolCall(String name, boolean success) {
        Counter.builder("ai.tool.call")
                .tag("name", safeTag(name))
                .tag("success", String.valueOf(success))
                .register(registry)
                .increment();
    }

    public void incModerationBlock(String rule, String scene) {
        Counter.builder("ai.moderation.block")
                .tag("rule", safeTag(rule))
                .tag("scene", safeTag(scene))
                .register(registry)
                .increment();
    }

    public void incQuotaRejected(String reason) {
        Counter.builder("ai.quota.rejected")
                .tag("reason", safeTag(reason))
                .register(registry)
                .increment();
    }

    private static String safeTag(String value) {
        return value == null || value.isEmpty() ? UNKNOWN : value;
    }
}
