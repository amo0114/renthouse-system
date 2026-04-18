package com.snowvictor.renthousebackend.modules.ai.observability;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

/**
 * 给 {@link ToolCallback} 套一层 Micrometer 计数器装饰。
 * <p>
 * 记录 {@code ai.tool.call{name,success}}：
 * <ul>
 *   <li>底层调用抛异常 → success=false，异常向上抛</li>
 *   <li>正常返回 → success=true（内层若已吞异常返回友好字符串，仍计入 true；此为任务书 §1.4 接受的折中）</li>
 * </ul>
 * </p>
 */
public class MetricsToolCallback implements ToolCallback {

    private final ToolCallback delegate;
    private final AiMetrics metrics;

    public MetricsToolCallback(ToolCallback delegate, AiMetrics metrics) {
        this.delegate = delegate;
        this.metrics = metrics;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String toolInput) {
        try {
            String result = delegate.call(toolInput);
            metrics.incToolCall(getToolDefinition().name(), true);
            return result;
        } catch (RuntimeException ex) {
            metrics.incToolCall(getToolDefinition().name(), false);
            throw ex;
        }
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        try {
            String result = delegate.call(toolInput, toolContext);
            metrics.incToolCall(getToolDefinition().name(), true);
            return result;
        } catch (RuntimeException ex) {
            metrics.incToolCall(getToolDefinition().name(), false);
            throw ex;
        }
    }
}
