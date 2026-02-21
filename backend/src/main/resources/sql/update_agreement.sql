-- 1. Agreement Table Modification
-- 增加生效时间
ALTER TABLE `agreement` ADD COLUMN `effective_time` datetime NULL COMMENT '合同生效时间';

-- 增加防止同一房源存在多个生效合同的约束 (active_uk)
-- 只有 status=3 (已生效) 且未删除时，active_uk 为 1，否则为 NULL
ALTER TABLE `agreement` ADD COLUMN `active_uk` tinyint GENERATED ALWAYS AS ( IF((status = 3 AND is_deleted = 0), 1, NULL) ) STORED NULL;

-- 添加唯一索引
ALTER TABLE `agreement` ADD UNIQUE INDEX `uk_house_active`(`house_id`, `active_uk`);

-- 增加租期重叠查询索引
CREATE INDEX `idx_house_date` ON `agreement`(`house_id`, `start_date`, `end_date`);

-- 2. Rent Bill Indices
-- 防止同一合同同月份同类型账单重复生成
CREATE UNIQUE INDEX `uk_agreement_month_type` ON `rent_bill`(`agreement_id`, `bill_month`, `bill_type`);

-- 优化账单任务查询 (根据应付日期和状态)
CREATE INDEX `idx_bill_due_status` ON `rent_bill`(`due_date`, `status`);

-- 3. Payment Record Index
-- 支付流水号唯一索引 (schema中已存在 uk_pay_no，这里仅做确保)
-- ALTER TABLE `payment_record` ADD UNIQUE INDEX `uk_pay_no`(`pay_no`);
