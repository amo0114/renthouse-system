package com.snowvictor.renthousebackend.modules.ai.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MetricsToolCallbackTest {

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
    void success_incrementsSuccessCounter() {
        ToolCallback raw = fakeTool("searchHouses", input -> "ok");
        MetricsToolCallback wrapped = new MetricsToolCallback(raw, metrics);

        assertThat(wrapped.call("{}"))
                .isEqualTo("ok");

        assertThat(registry.find("ai.tool.call")
                .tag("name", "searchHouses").tag("success", "true")
                .counter().count()).isEqualTo(1d);
    }

    @Test
    void runtimeException_incrementsFailureAndRethrows() {
        ToolCallback raw = fakeTool("getHouseDetail", input -> { throw new IllegalStateException("boom"); });
        MetricsToolCallback wrapped = new MetricsToolCallback(raw, metrics);

        assertThatThrownBy(() -> wrapped.call("{}"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");

        assertThat(registry.find("ai.tool.call")
                .tag("name", "getHouseDetail").tag("success", "false")
                .counter().count()).isEqualTo(1d);
    }

    private interface CallFn {
        String call(String input);
    }

    private static ToolCallback fakeTool(String name, CallFn fn) {
        ToolDefinition def = DefaultToolDefinition.builder()
                .name(name)
                .description("test")
                .inputSchema("{}")
                .build();
        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() { return def; }

            @Override
            public String call(String toolInput) { return fn.call(toolInput); }
        };
    }
}
