package com.snowvictor.renthousebackend.modules.chat.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ChatSessionListItemVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sessionId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long tenantId;
    
    @JsonSerialize(using = ToStringSerializer.class)
    private Long landlordId;

    /** 对端用户信息（最常用：昵称+头像） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long peerUserId;
    private String peerName;
    private String peerAvatar;

    /** 最近上下文房源 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastHouseId;
    private String lastHouseTitle; // 可选：你愿意就查，不愿意就先不查

    /** 最后消息快照 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastMsgId;
    private Integer lastMsgType;
    private String lastMsgContent;
    
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastMsgSenderId;
    private LocalDateTime lastMsgTime;

    /** 当前用户看到的未读数 */
    private Integer unreadCount;
}
