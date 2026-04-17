package com.snowvictor.renthousebackend.modules.ai.moderation;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 内容审核命中日志。
 * <p>
 * 仅保存内容哈希与前 256 字符摘要，避免敏感词原文在数据库层面二次扩散。
 * </p>
 */
@Data
@Builder
@TableName("ai_moderation_log")
public class AiModerationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String sessionId;

    /** INPUT / OUTPUT */
    private String scene;

    /** SENSITIVE_WORD / PROMPT_INJECTION / CLOUD_MODERATION */
    private String ruleType;

    /** 命中词或规则 ID，逗号分隔 */
    private String hitWords;

    private String contentHash;

    private String contentSample;

    /** BLOCK / MASK / PASS_WITH_WARN */
    private String action;

    private LocalDateTime createTime;
}
