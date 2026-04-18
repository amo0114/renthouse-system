package com.snowvictor.renthousebackend.modules.ai.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 限流与额度配置。
 * <pre>
 * ai:
 *   ratelimit:
 *     qps: 2
 *     daily-tokens: 100000
 *     single-input-max-tokens: 4000
 * </pre>
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai.ratelimit")
public class AiRateLimitProperties {

    /** 单用户每秒最大请求数 */
    private int qps = 2;

    /** 单用户单日最大 token 数（input + output 累计） */
    private long dailyTokens = 100_000L;

    /** 单次请求 input token 上限（超出截断历史消息） */
    private int singleInputMaxTokens = 4_000;
}
