package com.snowvictor.renthousebackend.modules.chat.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ChatMessageItemVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sessionId;
    
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fromUserId;
    
    @JsonSerialize(using = ToStringSerializer.class)
    private Long toUserId;

    private String clientMsgId;

    private Integer contentType;
    private String content;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long houseId;
    private String fileId;

    private String bizType;
    
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    private Integer isRead;
    private LocalDateTime readTime;

    private Integer isRecalled;
    private LocalDateTime recallTime;

    private LocalDateTime createTime;
}
