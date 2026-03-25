/*
 一键部署初始化种子数据

 说明：
 1. 该文件只放“可重复执行”的基础种子数据，不放业务数据。
 2. 与 rent_house_db-new.sql 配合使用：前者建表，后者补管理员账号和必需字典。
 3. 默认管理员账号：
    username: admin
    password: Admin@123456
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- 默认管理员账号
-- ----------------------------
INSERT INTO `sys_user` (
  `username`, `password`, `nickname`, `gender`, `role`, `status`, `create_time`, `update_time`, `is_deleted`
)
VALUES (
  'admin',
  '$2b$12$SnDVEL5oO2X/Wk5/syPsuumSX4osYlDCcCoKvE2b/xQWvf6dANMfu',
  '系统管理员',
  0,
  1,
  1,
  NOW(),
  NOW(),
  0
)
ON DUPLICATE KEY UPDATE
  `password` = VALUES(`password`),
  `nickname` = VALUES(`nickname`),
  `role` = VALUES(`role`),
  `status` = VALUES(`status`),
  `is_deleted` = 0,
  `update_time` = NOW();

-- ----------------------------
-- 字典类型
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'user_role', '用户角色', NULL, 10, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_role' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'user_status', '用户状态', NULL, 20, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_status' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'house_status', '房源状态', NULL, 30, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'house_status' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'pay_method', '付款方式', NULL, 40, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'pay_method' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'orientation', '房屋朝向', NULL, 50, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'decoration', '装修情况', NULL, 60, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'decoration' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'facility', '配套设施', NULL, 70, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'repair_type', '报修类型', NULL, 80, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'repair_type' AND `is_deleted` = 0
);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT 0, 'rent_guide', '租房须知', NULL, 90, NULL, '初始化字典类型', 1, NOW(), NOW(), 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'rent_guide' AND `is_deleted` = 0
);

-- ----------------------------
-- user_role
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'user_role', '管理员', '1', 10, 'danger', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_role' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'user_role' AND `value` = '1' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'user_role', '房东', '2', 20, 'warning', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_role' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'user_role' AND `value` = '2' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'user_role', '租客', '3', 30, 'success', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_role' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'user_role' AND `value` = '3' AND `is_deleted` = 0);

-- ----------------------------
-- user_status
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'user_status', '禁用', '0', 10, 'danger', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_status' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'user_status' AND `value` = '0' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'user_status', '正常', '1', 20, 'success', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'user_status' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'user_status' AND `value` = '1' AND `is_deleted` = 0);

-- ----------------------------
-- house_status
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'house_status', '审核中', '0', 10, 'warning', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'house_status' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'house_status' AND `value` = '0' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'house_status', '已发布', '1', 20, 'success', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'house_status' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'house_status' AND `value` = '1' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'house_status', '已租出', '2', 30, 'primary', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'house_status' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'house_status' AND `value` = '2' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'house_status', '已下架', '3', 40, 'info', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'house_status' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'house_status' AND `value` = '3' AND `is_deleted` = 0);

-- ----------------------------
-- pay_method
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'pay_method', '押一付一', 'y1f1', 10, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'pay_method' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'pay_method' AND `value` = 'y1f1' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'pay_method', '押一付三', 'y1f3', 20, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'pay_method' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'pay_method' AND `value` = 'y1f3' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'pay_method', '押二付一', 'y2f1', 30, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'pay_method' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'pay_method' AND `value` = 'y2f1' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'pay_method', '押一付六', 'y1f6', 40, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'pay_method' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'pay_method' AND `value` = 'y1f6' AND `is_deleted` = 0);

-- ----------------------------
-- orientation
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'orientation', '朝东', 'east', 10, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'orientation' AND `value` = 'east' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'orientation', '朝南', 'south', 20, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'orientation' AND `value` = 'south' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'orientation', '朝西', 'west', 30, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'orientation' AND `value` = 'west' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'orientation', '朝北', 'north', 40, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'orientation' AND `value` = 'north' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'orientation', '东南', 'east_south', 50, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'orientation' AND `value` = 'east_south' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'orientation', '西南', 'west_south', 60, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'orientation' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'orientation' AND `value` = 'west_south' AND `is_deleted` = 0);

-- ----------------------------
-- decoration
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'decoration', '毛坯', 'rough', 10, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'decoration' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'decoration' AND `value` = 'rough' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'decoration', '简装', 'simple', 20, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'decoration' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'decoration' AND `value` = 'simple' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'decoration', '精装', 'fine', 30, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'decoration' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'decoration' AND `value` = 'fine' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'decoration', '豪装', 'luxury', 40, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'decoration' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'decoration' AND `value` = 'luxury' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'decoration', '奢装', 'superluxury', 50, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'decoration' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'decoration' AND `value` = 'superluxury' AND `is_deleted` = 0);

-- ----------------------------
-- facility
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '空调', 'air_conditioner', 10, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'air_conditioner' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '宽带', 'broadband', 20, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'broadband' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '衣柜', 'wardrobe', 30, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'wardrobe' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '热水器', 'water_heater', 40, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'water_heater' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '洗衣机', 'washer', 50, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'washer' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '冰箱', 'refrigerator', 60, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'refrigerator' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '电视', 'tv', 70, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'tv' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '电梯', 'elevator', 80, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'elevator' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '床', 'bed', 90, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'bed' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'facility', '沙发', 'sofa', 100, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'facility' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'facility' AND `value` = 'sofa' AND `is_deleted` = 0);

-- ----------------------------
-- repair_type
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'repair_type', '水电问题', '1', 10, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'repair_type' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'repair_type' AND `value` = '1' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'repair_type', '家电故障', '2', 20, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'repair_type' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'repair_type' AND `value` = '2' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'repair_type', '家具损坏', '3', 30, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'repair_type' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'repair_type' AND `value` = '3' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'repair_type', '门窗问题', '4', 40, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'repair_type' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'repair_type' AND `value` = '4' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'repair_type', '其他问题', '5', 50, NULL, NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'repair_type' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'repair_type' AND `value` = '5' AND `is_deleted` = 0);

-- ----------------------------
-- rent_guide
-- ----------------------------
INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'rent_guide', '签约前必看：租房合同注意事项', 'contract_tips', 10,
'1. 核验出租人身份与产权或授权文件是否一致。
2. 核对租金、押金、付款周期、违约责任是否写清。
3. 明确水电燃气、物业费、网费等费用承担方。
4. 交接时建议拍照留证，形成家具家电清单。
5. 提前解约、转租限制、押金退还时间要明确。', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'rent_guide' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'rent_guide' AND `value` = 'contract_tips' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'rent_guide', '租金判断参考：别只看挂牌价', 'rent_reference', 20,
'1. 同区域租金要结合地铁距离、楼龄、装修和朝向综合判断。
2. 务必确认是否包含物业费、采暖费和其他附加费用。
3. 建议对比 3 到 5 套同类房源后再决定。
4. 对明显低于市场价的房源保持警惕，先核验真实性再付款。', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'rent_guide' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'rent_guide' AND `value` = 'rent_reference' AND `is_deleted` = 0);

INSERT INTO `sys_dict` (`parent_id`, `code`, `name`, `value`, `sort`, `style`, `remark`, `status`, `create_time`, `update_time`, `is_deleted`)
SELECT p.id, 'rent_guide', '防骗提醒：如何识别虚假房源', 'fake_house_tips', 30,
'1. 警惕先交定金再看房，正规流程应先验房再签约。
2. 核对房源图片与实景是否一致，重点看户型、朝向和楼层。
3. 尽量通过平台留痕沟通与支付，避免私下交易。
4. 要求查看产权证明、身份证明和必要授权文件。
5. 发现异常及时保留聊天记录、合同截图和转账凭证。', NULL, 1, NOW(), NOW(), 0
FROM (SELECT `id` FROM `sys_dict` WHERE `parent_id` = 0 AND `code` = 'rent_guide' AND `is_deleted` = 0 ORDER BY `id` LIMIT 1) p
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict` WHERE `code` = 'rent_guide' AND `value` = 'fake_house_tips' AND `is_deleted` = 0);

SET FOREIGN_KEY_CHECKS = 1;
