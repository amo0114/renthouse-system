-- =====================================================
-- 增量脚本：房源表增加 adcode 字段
-- 执行时间：2026-02-21
-- 说明：为房源表增加城市代码和区县代码字段，实现精确区域匹配
-- =====================================================

-- 1. 新增字段
ALTER TABLE `house`
ADD COLUMN `city_adcode` VARCHAR(10) NULL DEFAULT NULL COMMENT '城市代码(adcode)' AFTER `city`,
ADD COLUMN `district_adcode` VARCHAR(10) NULL DEFAULT NULL COMMENT '区县代码(adcode)' AFTER `district`;

-- 2. 新增索引（adcode 精确匹配比名称模糊匹配更高效）
ALTER TABLE `house`
ADD INDEX `idx_city_adcode`(`city_adcode` ASC) USING BTREE,
ADD INDEX `idx_district_adcode`(`district_adcode` ASC) USING BTREE;

-- 3. 注释更新（可选）
-- ALTER TABLE `house` MODIFY `city` VARCHAR(20) COMMENT '城市名称';
-- ALTER TABLE `house` MODIFY `district` VARCHAR(20) COMMENT '区县名称';

-- =====================================================
-- 数据迁移说明：
-- 历史数据需要根据 province + city + district + address 调用高德 API 回填 adcode
-- 建议使用后端定时任务或一次性脚本执行，避免在数据库层直接处理
--
-- 迁移逻辑伪代码：
-- 1. SELECT id, province, city, district, address FROM house WHERE city_adcode IS NULL OR district_adcode IS NULL
-- 2. 对每条记录调用高德地理编码 API 获取 adcode
-- 3. UPDATE house SET city_adcode = ?, district_adcode = ? WHERE id = ?
--
-- 注意事项：
-- - 高德 API 有 QPS 限制，需要控制调用频率
-- - 部分地址可能无法精确匹配，需要人工处理
-- - 迁移完成后建议重新验证数据完整性
-- =====================================================
