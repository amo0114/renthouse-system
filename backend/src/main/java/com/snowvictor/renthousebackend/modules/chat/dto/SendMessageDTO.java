package com.snowvictor.renthousebackend.modules.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SendMessageDTO {

    @NotNull(message = "sessionId不能为空")
    private Long sessionId;

    @NotBlank(message = "clientMsgId不能为空")
    private String clientMsgId;

    /**
     * 1-文字 2-图片 3-房源卡片 4-系统/业务消息
     */
    @NotNull(message = "contentType不能为空")
    private Integer contentType;

    @NotBlank(message = "content不能为空")
    private String content;

    /** 上下文房源ID（建议从房源详情进入会话时带上） */
    private Long houseId;

    /** 图片/文件消息时可填 */
    private String fileId;

    /** 业务卡片可选 */
    private String bizType;
    private Long bizId;
}
