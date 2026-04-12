package com.snowvictor.renthousebackend.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("ai_message")
public class AiMessage extends BaseEntity {
    private Long userId;
    private String sessionId;
    private String messageUid;
    private String role;
    private String contentType;
    private String content;
    private Integer tokensUsed;
    private String modelName;
    private String requestId;
    private String finishReason;
}