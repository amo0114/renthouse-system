package com.snowvictor.renthousebackend.modules.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 演示数据 seed 结果
 *
 * @author MoYuan
 */
@Data
@Builder
@Schema(description = "演示数据 seed 结果")
public class DemoSeedResultVO {

    @Schema(description = "新建/复用的用户数")
    private int users;

    @Schema(description = "新建房源数")
    private int houses;

    @Schema(description = "新建预约数")
    private int appointments;

    @Schema(description = "新建合同数")
    private int agreements;

    @Schema(description = "新建账单数")
    private int bills;

    @Schema(description = "新建聊天会话数")
    private int chatSessions;

    @Schema(description = "新建聊天消息数")
    private int chatMessages;

    @Schema(description = "执行日志，前端按行展示")
    private List<String> logs;

    @Schema(description = "总耗时（毫秒）")
    private long elapsedMs;
}
