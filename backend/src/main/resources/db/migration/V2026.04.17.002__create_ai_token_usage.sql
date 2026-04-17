-- AI Token 消耗账单
-- 记录每次 AI 调用的 input/output token 消耗，用于对账、用户额度统计、成本分析
CREATE TABLE IF NOT EXISTS `ai_token_usage` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `session_id` VARCHAR(128) DEFAULT NULL COMMENT '会话ID',
    `model` VARCHAR(64) NOT NULL COMMENT '模型标识，如 deepseek-ai/DeepSeek-V3.2',
    `input_tokens` INT NOT NULL DEFAULT 0 COMMENT '输入token数',
    `output_tokens` INT NOT NULL DEFAULT 0 COMMENT '输出token数',
    `total_tokens` INT NOT NULL DEFAULT 0 COMMENT '总token数',
    `cost_cents` INT NOT NULL DEFAULT 0 COMMENT '折算成本，单位分（可选，按模型定价换算）',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_time` (`user_id`, `create_time`),
    KEY `idx_model` (`model`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI Token 消耗账单';
