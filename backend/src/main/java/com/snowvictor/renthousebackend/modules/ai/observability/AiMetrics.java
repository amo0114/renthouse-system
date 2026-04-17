package com.snowvictor.renthousebackend.modules.ai.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * AI 链路 Micrometer 指标。
 * <p>
 * 指标集：
 * <ul>
 *   <li>{@code ai.request.count{status}} — 请求总量，status=success|error|blocked</li>
 *   <li>{@code ai.tokens.total{type}} — Token 累计，type=input|output</li>
 *   <li>{@code ai.first_token_latency} — 流式首 Token 延迟 Timer</li>
 *   <li>{@code ai.tool.call{name,success}} — Tool 调用计数</li>
 *   <li>{@code ai.moderation.block{rule,scene}} — 拦截次数</li>
 *   <li>{@code ai.quota.rejected{reason}} — 额度/限流拒绝次数</li>
 * </ul>
 * 指标通过 {@code /actuator/metrics} 暴露；若需 Prometheus 抓取，
 * 可另加 {@code micrometer-registry-prometheus} 依赖，无需改本类。
 * </p>
 */
@Component
@RequiredArgsConstructor
public class AiMetrics {

    private final MeterRegistry registry;

    private Timer firstTokenLatency;

    @PostConstruct
    void init() {
        firstTokenLatency = Timer.builder("ai.first_token_latency")
                .description("流式场景下首个 Token 到达时间")
                .register(registry);
    }

    public void incRequest(String status) {
        Counter.builder("ai.request.count")
                .tag("status", status == null ? "unknown" : status)
                .register(registry)
                .increment();
    }

    public void incTokens(String type, long amount) {
        if (amount <= 0) return;
        Counter.builder("ai.tokens.total")
                .tag("type", type)
                .register(registry)
                .increment(amount);
    }

    public void recordFirstTokenLatency(long nanos) {
        firstTokenLatency.record(java.time.Duration.ofNanos(nanos));
    }

    public void incToolCall(String name, boolean success) {
        Counter.builder("ai.tool.call")
                .tag("name", name == null ? "unknown" : name)
                .tag("success", String.valueOf(success))
                .register(registry)
                .increment();
    }

    public void incModerationBlock(String rule, String scene) {
        Counter.builder("ai.moderation.block")
                .tag("rule", rule == null ? "unknown" : rule)
                .tag("scene", scene == null ? "unknown" : scene)
                .register(registry)
                .increment();
    }

    public void incQuotaRejected(String reason) {
        Counter.builder("ai.quota.rejected")
                .tag("reason", reason == null ? "unknown" : reason)
                .register(registry)
                .increment();
    }
}
