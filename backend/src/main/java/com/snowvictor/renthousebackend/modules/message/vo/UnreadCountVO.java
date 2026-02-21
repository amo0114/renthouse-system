package com.snowvictor.renthousebackend.modules.message.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "未读消息计数")
public class UnreadCountVO {
    
    @Schema(description = "系统消息未读数")
    private Long sysUnreadCount;
    
    @Schema(description = "聊天消息未读数")
    private Long chatUnreadCount;
    
    @Schema(description = "总未读数")
    public Long getTotalUnreadCount() {
        return (sysUnreadCount == null ? 0 : sysUnreadCount) + 
               (chatUnreadCount == null ? 0 : chatUnreadCount);
    }
}
