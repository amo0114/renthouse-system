package com.snowvictor.renthousebackend.modules.system.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端日志展示 VO
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SysLogVO {

    private Long id;

    private LocalDateTime createTime;

    private Long userId;

    private String username;

    private String module;

    private String operation;

    private String method;

    private String params;

    private String result;

    private Byte status;

    private String errorMsg;

    private Long time;

    private String ip;

    private String userAgent;
}
