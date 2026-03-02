package com.snowvictor.renthousebackend.modules.chat.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.List;

@Data
public class ChatMessagePageVO {
    private List<ChatMessageItemVO> list;

    /** 下一页游标（更早一页用这个） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nextCursorId;

    /** 是否还有更早消息 */
    private Boolean hasMore;
}
