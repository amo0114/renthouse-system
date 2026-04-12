package com.snowvictor.renthousebackend.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("ai_conversation")
public class AiConversation extends BaseEntity {
    private Long userId;
    private String sessionId;
    private String title;
    private String lastPreview;
    private Integer msgCount;
    private LocalDateTime lastActiveAt;
}