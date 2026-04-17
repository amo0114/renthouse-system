package com.snowvictor.renthousebackend.modules.ai.moderation;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * 内容审核结果。
 * <p>
 * blocked=true 时表示命中规则必须拦截；
 * hitWords 列出命中的敏感词或规则 ID，用于审计日志和告警。
 * </p>
 */
@Value
@Builder
public class ModerationResult {

    boolean blocked;

    /** 命中规则分类：SENSITIVE_WORD / PROMPT_INJECTION / CLOUD_MODERATION */
    String ruleType;

    /** 命中的词或规则标识，可能多个 */
    List<String> hitWords;

    /** 返回给用户的提示（不包含敏感词原文，防二次扩散） */
    String userMessage;

    public static ModerationResult pass() {
        return ModerationResult.builder().blocked(false).build();
    }
}
