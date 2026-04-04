-- 事件补偿表
-- 用于 AFTER_COMMIT 事件失败后的自动重试
CREATE TABLE IF NOT EXISTS `event_compensation` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `event_type` VARCHAR(64) NOT NULL COMMENT '事件类型：AGREEMENT_TERMINATED_BILL_VOID, AGREEMENT_EXPIRED_BILL_VOID',
    `biz_id` BIGINT NOT NULL COMMENT '业务ID：合同ID',
    `payload` JSON DEFAULT NULL COMMENT '事件载荷JSON，包含业务上下文',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0-PENDING, 1-SUCCESS, 2-FAILED',
    `retry_count` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
    `next_retry_time` DATETIME DEFAULT NULL COMMENT '下次重试时间',
    `last_error` VARCHAR(1024) DEFAULT NULL COMMENT '最后错误信息',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_event_type_biz_id` (`event_type`, `biz_id`),
    KEY `idx_status_next_retry` (`status`, `next_retry_time`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='事件补偿表';
