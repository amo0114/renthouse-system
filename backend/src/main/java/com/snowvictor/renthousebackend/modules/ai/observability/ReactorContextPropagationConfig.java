package com.snowvictor.renthousebackend.modules.ai.observability;

import io.micrometer.context.ContextRegistry;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Hooks;

/**
 * 启用 Reactor 自动上下文传播，并注册 AI 链路 MDC 字段为 ThreadLocalAccessor。
 * <p>
 * 生效后，入口线程写入的 MDC 字段会随 Reactor Subscriber 切线程自动恢复，
 * 保证 {@code log.info} 在 Scheduler 线程里依然能输出 traceId / userId / sessionId / role。
 * </p>
 * 依赖 {@code io.micrometer:context-propagation}（Spring Boot 3 默认引入）。
 */
@Configuration
public class ReactorContextPropagationConfig {

    @PostConstruct
    void install() {
        Hooks.enableAutomaticContextPropagation();
        ContextRegistry registry = ContextRegistry.getInstance();
        registerMdcKey(registry, AiMdcContext.KEY_TRACE_ID);
        registerMdcKey(registry, AiMdcContext.KEY_USER_ID);
        registerMdcKey(registry, AiMdcContext.KEY_SESSION_ID);
        registerMdcKey(registry, AiMdcContext.KEY_ROLE);
    }

    private static void registerMdcKey(ContextRegistry registry, String key) {
        registry.registerThreadLocalAccessor(
                key,
                () -> org.slf4j.MDC.get(key),
                value -> org.slf4j.MDC.put(key, value),
                () -> org.slf4j.MDC.remove(key)
        );
    }
}
