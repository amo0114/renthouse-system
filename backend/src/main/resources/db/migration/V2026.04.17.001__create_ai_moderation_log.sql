-- AI 内容审核命中日志表
-- 记录 ModerationAdvisor 拦截的每一次请求（入参/出参），用于合规审计与规则调优
CREATE TABLE IF NOT EXISTS `ai_moderation_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT DEFAULT NULL COMMENT '用户ID',
    `session_id` VARCHAR(128) DEFAULT NULL COMMENT '会话ID',
    `scene` VARCHAR(16) NOT NULL COMMENT '场景：INPUT / OUTPUT',
    `rule_type` VARCHAR(32) NOT NULL COMMENT '规则类型：SENSITIVE_WORD / PROMPT_INJECTION / CLOUD_MODERATION',
    `hit_words` VARCHAR(512) DEFAULT NULL COMMENT '命中词或规则ID（逗号分隔）',
    `content_hash` VARCHAR(64) NOT NULL COMMENT '原始内容SHA-256，仅保存哈希避免二次扩散',
    `content_sample` VARCHAR(256) DEFAULT NULL COMMENT '脱敏后的内容摘要（最多256字符）',
    `action` VARCHAR(16) NOT NULL DEFAULT 'BLOCK' COMMENT '处置：BLOCK / MASK / PASS_WITH_WARN',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_time` (`user_id`, `create_time`),
    KEY `idx_rule_type` (`rule_type`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI内容审核命中日志';
