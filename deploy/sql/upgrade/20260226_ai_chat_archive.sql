-- =============================================
-- AI 会话表
-- =============================================
CREATE TABLE `ai_conversation` (
  `id`              BIGINT NOT NULL AUTO_INCREMENT,
  `user_id`         BIGINT NOT NULL COMMENT '用户ID',
  `session_id`      VARCHAR(64) NOT NULL COMMENT '业务会话ID(不含userId前缀)',
  `title`           VARCHAR(100) DEFAULT '新会话' COMMENT '会话标题',
  `last_preview`    VARCHAR(500) DEFAULT NULL COMMENT '最后消息预览',
  `msg_count`       INT DEFAULT 0 COMMENT '消息条数',
  `last_active_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
  `create_time`     DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted`      TINYINT DEFAULT 0 COMMENT '逻辑删除:0-否 1-是',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_session` (`user_id`, `session_id`),
  KEY `idx_user_list` (`user_id`, `is_deleted`, `last_active_at` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI对话会话表';

-- =============================================
-- AI 消息表
-- =============================================
CREATE TABLE `ai_message` (
  `id`              BIGINT NOT NULL AUTO_INCREMENT,
  `user_id`         BIGINT NOT NULL COMMENT '用户ID',
  `session_id`      VARCHAR(64) NOT NULL COMMENT '业务会话ID',
  `message_uid`     VARCHAR(64) NOT NULL COMMENT '消息幂等键(生产端生成)',
  `role`            VARCHAR(16) NOT NULL COMMENT '角色:USER/ASSISTANT/SYSTEM',
  `content_type`    VARCHAR(16) NOT NULL DEFAULT 'text' COMMENT '内容类型:text/markdown/json/image_url',
  `content`         MEDIUMTEXT NOT NULL COMMENT '消息内容',
  `tokens_used`     INT DEFAULT NULL COMMENT 'Token消耗数(assistant消息时记录)',
  `model_name`      VARCHAR(64) DEFAULT NULL COMMENT '模型名称(assistant消息时记录)',
  `request_id`      VARCHAR(128) DEFAULT NULL COMMENT 'LLM请求ID(用于日志关联与问题排查)',
  `finish_reason`   VARCHAR(32) DEFAULT NULL COMMENT '结束原因:stop/length/content_filter/tool_calls',
  `create_time`     DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted`      TINYINT DEFAULT 0 COMMENT '逻辑删除:0-否 1-是',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_msg_uid` (`user_id`, `session_id`, `message_uid`),
  KEY `idx_session_page` (`user_id`, `session_id`, `is_deleted`, `id` ASC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI对话消息表';