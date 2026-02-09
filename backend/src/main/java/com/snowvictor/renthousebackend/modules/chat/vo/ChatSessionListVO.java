package com.snowvictor.renthousebackend.modules.chat.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.List;

@Data
public class ChatSessionListVO {
    private List<ChatSessionListItemVO> list;

    /** 下一页游标：用最后一个会话的 lastMsgId */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nextCursorLastMsgId;

    /** 下一页游标：用最后一个会话的 sessionId */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nextCursorSessionId;

    private Boolean hasMore;
}
