package com.snowvictor.renthousebackend.modules.ai.memory;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 对话记忆压缩 / 标题生成相关参数。
 * <p>
 * 配置前缀：{@code ai.memory}。
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai.memory")
public class MemoryCompactionProperties {

    /**
     * 压缩是否启用。关闭时 RollingSummarizer 直接短路，不触发 LLM。
     */
    private boolean compactionEnabled = true;

    /**
     * 消息数超过该阈值时开始压缩（仅统计 USER / ASSISTANT，不含 METADATA）。
     */
    private int compactTriggerSize = 20;

    /**
     * 每次压缩的最老消息条数（在达到 trigger 之后取最老 N 条压缩为一条摘要）。
     */
    private int compactBatchSize = 10;

    /**
     * 压缩后要保留的最小近期消息条数（防止压缩导致上下文过短）。
     */
    private int keepRecent = 10;

    /**
     * 是否启用 LLM 自动生成会话标题。
     */
    private boolean titleEnabled = true;

    /**
     * 达到该消息数时触发一次性标题生成（通常 6 = 前 3 轮）。
     */
    private int titleTriggerSize = 6;

    /**
     * 标题最大字符数。
     */
    private int titleMaxLength = 15;
}
