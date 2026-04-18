package com.snowvictor.renthousebackend.modules.ai.billing;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI Token 消耗账单。记录每次模型调用的 input/output token 数。
 */
@Data
@Builder
@TableName("ai_token_usage")
public class AiTokenUsage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String sessionId;

    private String model;

    private Integer inputTokens;

    private Integer outputTokens;

    private Integer totalTokens;

    /** 成本，单位分 */
    private Integer costCents;

    private LocalDateTime createTime;
}
