package com.snowvictor.renthousebackend.modules.chat.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SendMessageVO {
    private Long messageId;
    private Long sessionId;
    private Long fromUserId;
    private Long toUserId;
    private String clientMsgId;

    private Integer contentType;
    private String content;
    private Long houseId;
    private String fileId;
    private String bizType;
    private Long bizId;

    private LocalDateTime createTime;

    /** 是否幂等命中（重复发送时 true） */
    private Boolean idempotentHit;
}
