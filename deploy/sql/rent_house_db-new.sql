/*
 RentHouse 数据库结构基线

 说明：
 1. 该文件仅保留结构定义，不包含业务数据。
 2. 初始化账号和字典种子数据请执行同目录下的 rent_house_seed.sql。
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for agreement
-- ----------------------------
DROP TABLE IF EXISTS `agreement`;
CREATE TABLE `agreement`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `contract_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '合同编号',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `tenant_id` bigint NOT NULL COMMENT '租客ID',
  `landlord_id` bigint NOT NULL COMMENT '房东ID',
  `start_date` date NOT NULL COMMENT '租期开始日期',
  `end_date` date NOT NULL COMMENT '租期结束日期',
  `rent_money` decimal(10, 2) NOT NULL COMMENT '月租金',
  `deposit_money` decimal(10, 2) NULL DEFAULT NULL COMMENT '押金金额',
  `pay_method` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '付款方式',
  `pay_day` int NULL DEFAULT 1 COMMENT '每月付款日',
  `content` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT '合同内容(HTML)',
  `tenant_sign` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '租客签名图片',
  `tenant_sign_time` datetime NULL DEFAULT NULL COMMENT '租客签名时间',
  `landlord_sign` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '房东签名图片',
  `landlord_sign_time` datetime NULL DEFAULT NULL COMMENT '房东签名时间',
  `sign_deadline` datetime NULL DEFAULT NULL COMMENT '签署截止时间(超时自动作废)',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-待签署 1-待房东签 2-待租客签 3-已生效 4-已到期 5-已解约 6-已作废',
  `terminate_reason` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '解约原因',
  `terminate_time` datetime NULL DEFAULT NULL COMMENT '解约时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `effective_time` datetime NULL DEFAULT NULL COMMENT '合同生效时间',
  `active_uk` tinyint GENERATED ALWAYS AS (if(((`status` = 3) and (`is_deleted` = 0)),1,NULL)) STORED NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_contract_no`(`contract_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_house_active`(`house_id` ASC, `active_uk` ASC) USING BTREE,
  INDEX `idx_tenant`(`tenant_id` ASC) USING BTREE,
  INDEX `idx_landlord`(`landlord_id` ASC) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_end_date`(`end_date` ASC) USING BTREE,
  INDEX `idx_house_date`(`house_id` ASC, `start_date` ASC, `end_date` ASC) USING BTREE,
  INDEX `idx_sign_deadline`(`sign_deadline` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '租赁合同表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_conversation
-- ----------------------------
DROP TABLE IF EXISTS `ai_conversation`;
CREATE TABLE `ai_conversation`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '业务会话ID(不含userId前缀)',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT '新会话' COMMENT '会话标题',
  `last_preview` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '最后消息预览',
  `msg_count` int NULL DEFAULT 0 COMMENT '消息条数',
  `last_active_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除:0-否 1-是',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_session`(`user_id` ASC, `session_id` ASC) USING BTREE,
  INDEX `idx_user_list`(`user_id` ASC, `is_deleted` ASC, `last_active_at` DESC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 36 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'AI对话会话表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_message
-- ----------------------------
DROP TABLE IF EXISTS `ai_message`;
CREATE TABLE `ai_message`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '业务会话ID',
  `message_uid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '消息幂等键(生产端生成)',
  `role` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '角色:USER/ASSISTANT/SYSTEM',
  `content_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL DEFAULT 'text' COMMENT '内容类型:text/markdown/json/image_url',
  `content` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '消息内容',
  `tokens_used` int NULL DEFAULT NULL COMMENT 'Token消耗数(assistant消息时记录)',
  `model_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '模型名称(assistant消息时记录)',
  `request_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT 'LLM请求ID(用于日志关联与问题排查)',
  `finish_reason` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '结束原因:stop/length/content_filter/tool_calls',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除:0-否 1-是',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_msg_uid`(`user_id` ASC, `session_id` ASC, `message_uid` ASC) USING BTREE,
  INDEX `idx_session_page`(`user_id` ASC, `session_id` ASC, `is_deleted` ASC, `id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 249 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'AI对话消息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for appointment
-- ----------------------------
DROP TABLE IF EXISTS `appointment`;
CREATE TABLE `appointment`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `appoint_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '预约编号',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `user_id` bigint NOT NULL COMMENT '预约人ID(租客)',
  `landlord_id` bigint NOT NULL COMMENT '房东ID',
  `appoint_date` date NOT NULL COMMENT '预约日期',
  `appoint_time` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '预约时间段',
  `contact_name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '联系人姓名',
  `contact_phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '联系电话',
  `message` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '留言备注',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-待确认 1-已确认 2-已取消 3-已完成 4-已爽约',
  `cancel_reason` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '取消原因',
  `cancel_by` tinyint NULL DEFAULT NULL COMMENT '取消方: 1-租客 2-房东',
  `complete_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `active_uk` tinyint GENERATED ALWAYS AS (if(((`status` in (0,1)) and (`is_deleted` = 0)),1,NULL)) STORED NULL,
  `appoint_start` datetime NULL DEFAULT NULL COMMENT '预约开始时间',
  `appoint_end` datetime NULL DEFAULT NULL COMMENT '预约结束时间',
  `time_slot_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '时间段编码，如 PM_14_18',
  `time_slot_text` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '时间段文案，如 下午',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_appoint_no`(`appoint_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_house_date_slot_active`(`house_id` ASC, `appoint_date` ASC, `time_slot_code` ASC, `active_uk` ASC) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE,
  INDEX `idx_landlord`(`landlord_id` ASC) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_appoint_date`(`appoint_date` ASC) USING BTREE,
  INDEX `idx_appoint_start`(`appoint_start` ASC) USING BTREE,
  INDEX `idx_house_date_slot`(`house_id` ASC, `appoint_date` ASC, `time_slot_code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 20 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '预约看房表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for browsing_history
-- ----------------------------
DROP TABLE IF EXISTS `browsing_history`;
CREATE TABLE `browsing_history`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '浏览时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_house`(`user_id` ASC, `house_id` ASC) USING BTREE,
  INDEX `idx_user_time`(`user_id` ASC, `create_time` DESC) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '浏览记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for chat_message
-- ----------------------------
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message`  (
  `id` bigint NOT NULL COMMENT '主键ID(雪花ID，适合游标分页)',
  `session_id` bigint NOT NULL COMMENT '所属会话ID(chat_session.id)',
  `from_user_id` bigint NOT NULL COMMENT '发送人ID(sys_user.id；系统消息可用0)',
  `to_user_id` bigint NOT NULL COMMENT '接收人ID(sys_user.id)',
  `client_msg_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '客户端消息ID(UUID/雪花ID)',
  `content_type` tinyint NOT NULL DEFAULT 1 COMMENT '内容类型:1-文字 2-图片 3-房源卡片 4-系统/业务消息',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '消息内容(文字/JSON)',
  `house_id` bigint NULL DEFAULT NULL COMMENT '上下文房源ID(house.id)',
  `file_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '关联 file_detail.id(type=2/文件类时使用)',
  `biz_type` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '业务类型:HOUSE/APPOINTMENT/AGREEMENT/REPAIR/BILL等',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '业务ID',
  `server_status` tinyint NOT NULL DEFAULT 1 COMMENT '服务端状态:1-已入库 2-已投递 3-投递失败',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '已读状态:0-未读 1-已读',
  `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
  `is_recalled` tinyint NOT NULL DEFAULT 0 COMMENT '是否撤回:0-否 1-是',
  `recall_time` datetime NULL DEFAULT NULL COMMENT '撤回时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除:0-否 1-是(风控/后台删除)',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_client_msg`(`session_id` ASC, `from_user_id` ASC, `client_msg_id` ASC) USING BTREE,
  INDEX `idx_session_id`(`session_id` ASC, `id` DESC) USING BTREE,
  INDEX `idx_house_id`(`house_id` ASC) USING BTREE,
  INDEX `idx_biz`(`biz_type` ASC, `biz_id` ASC) USING BTREE,
  INDEX `idx_file`(`file_id` ASC) USING BTREE,
  INDEX `idx_to_user_ctime`(`to_user_id` ASC, `create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '聊天消息表(模式B：上下文房源+业务关联)' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for chat_session
-- ----------------------------
DROP TABLE IF EXISTS `chat_session`;
CREATE TABLE `chat_session`  (
  `id` bigint NOT NULL COMMENT '主键ID(雪花/发号器)',
  `tenant_id` bigint NOT NULL COMMENT '租客ID(sys_user.id)',
  `landlord_id` bigint NOT NULL COMMENT '房东ID(sys_user.id)',
  `last_house_id` bigint NULL DEFAULT NULL COMMENT '最近关联房源ID(house.id)',
  `last_msg_id` bigint NOT NULL DEFAULT 0 COMMENT '最后一条消息ID',
  `last_msg_content` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '最后消息摘要(前200字)',
  `last_msg_type` tinyint NOT NULL DEFAULT 1 COMMENT '最后消息类型:1-文字 2-图片 3-房源卡片 4-系统消息',
  `last_msg_sender_id` bigint NULL DEFAULT NULL COMMENT '最后消息发送者ID',
  `last_msg_time` datetime NULL DEFAULT NULL COMMENT '最后消息时间(冗余展示用)',
  `tenant_read_msg_id` bigint NOT NULL DEFAULT 0 COMMENT '租客已读到的消息ID',
  `landlord_read_msg_id` bigint NOT NULL DEFAULT 0 COMMENT '房东已读到的消息ID',
  `tenant_unread_count` int NOT NULL DEFAULT 0 COMMENT '租客未读数',
  `landlord_unread_count` int NOT NULL DEFAULT 0 COMMENT '房东未读数',
  `tenant_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '租客删除:0-否 1-是',
  `landlord_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '房东删除:0-否 1-是',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '会话状态:0-已关闭 1-活跃',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除:0-否 1-是',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_pair`(`tenant_id` ASC, `landlord_id` ASC) USING BTREE,
  INDEX `idx_tenant_list`(`tenant_id` ASC, `tenant_deleted` ASC, `status` ASC, `last_msg_id` DESC) USING BTREE,
  INDEX `idx_landlord_list`(`landlord_id` ASC, `landlord_deleted` ASC, `status` ASC, `last_msg_id` DESC) USING BTREE,
  INDEX `idx_last_house`(`last_house_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '聊天会话表(模式B：按人会话)' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for file_detail
-- ----------------------------
DROP TABLE IF EXISTS `file_detail`;
CREATE TABLE `file_detail`  (
  `id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '文件ID',
  `url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '文件访问地址',
  `size` bigint NULL DEFAULT NULL COMMENT '文件大小(字节)',
  `filename` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '存储文件名',
  `original_filename` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '原始文件名',
  `base_path` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '基础存储路径',
  `path` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '存储路径',
  `ext` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '文件扩展名',
  `content_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT 'MIME类型',
  `platform` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '存储平台',
  `th_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '缩略图访问路径',
  `th_filename` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '缩略图名称',
  `th_size` bigint NULL DEFAULT NULL COMMENT '缩略图大小',
  `th_content_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '缩略图MIME类型',
  `object_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '文件所属对象ID',
  `object_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '文件所属对象类型',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '文件状态:0-TEMP临时,1-BOUND已绑定,2-TO_DELETE待删,3-DELETING删除中,4-DELETED已删,5-DELETE_FAIL删除失败',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_object`(`object_type` ASC, `object_id` ASC) USING BTREE,
  INDEX `idx_file_status_ctime`(`status` ASC, `create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '文件记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for house
-- ----------------------------
DROP TABLE IF EXISTS `house`;
CREATE TABLE `house`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `landlord_id` bigint NOT NULL COMMENT '房东ID',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '房源标题',
  `province` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '省',
  `city` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '市',
  `city_adcode` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '城市代码(adcode)',
  `district` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '区/县',
  `district_adcode` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '区县代码(adcode)',
  `address` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '详细地址',
  `longitude` decimal(10, 6) NULL DEFAULT NULL COMMENT '经度',
  `latitude` decimal(10, 6) NULL DEFAULT NULL COMMENT '纬度',
  `rent` decimal(10, 2) NOT NULL COMMENT '月租金(元)',
  `deposit` decimal(10, 2) NULL DEFAULT NULL COMMENT '押金(元)',
  `pay_method` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT '押一付三' COMMENT '付款方式',
  `rent_type` tinyint NULL DEFAULT 1 COMMENT '租赁类型: 1-整租 2-合租',
  `house_type` tinyint NULL DEFAULT 1 COMMENT '房屋类型: 1-住宅 2-公寓 3-别墅',
  `area` decimal(8, 2) NULL DEFAULT NULL COMMENT '面积(平米)',
  `room_num` int NULL DEFAULT NULL COMMENT '室',
  `hall_num` int NULL DEFAULT NULL COMMENT '厅',
  `toilet_num` int NULL DEFAULT NULL COMMENT '卫',
  `floor` int NULL DEFAULT NULL COMMENT '所在楼层',
  `total_floor` int NULL DEFAULT NULL COMMENT '总楼层',
  `orientation` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '朝向',
  `decoration` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '装修情况',
  `build_year` int NULL DEFAULT NULL COMMENT '建造年份',
  `facilities` json NULL COMMENT '配套设施(JSON数组)',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT '房源描述',
  `cover_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '封面图URL',
  `check_in_time` date NULL DEFAULT NULL COMMENT '可入住日期',
  `min_lease` int NULL DEFAULT 12 COMMENT '最短租期(月)',
  `view_count` int NULL DEFAULT 0 COMMENT '浏览次数',
  `collect_count` int NULL DEFAULT 0 COMMENT '收藏次数',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-审核中 1-已发布 2-已租出 3-已下架',
  `audit_remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '审核备注',
  `offline_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '下架原因',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_landlord`(`landlord_id` ASC) USING BTREE,
  INDEX `idx_city_district`(`city` ASC, `district` ASC) USING BTREE,
  INDEX `idx_rent`(`rent` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_city_adcode`(`city_adcode` ASC) USING BTREE,
  INDEX `idx_district_adcode`(`district_adcode` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12525 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '房源信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for house_comment
-- ----------------------------
DROP TABLE IF EXISTS `house_comment`;
CREATE TABLE `house_comment`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `user_id` bigint NOT NULL COMMENT '评价人ID',
  `agreement_id` bigint NULL DEFAULT NULL COMMENT '关联合同ID',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '评价内容',
  `score` tinyint NULL DEFAULT 5 COMMENT '评分: 1-5分',
  `images` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '评价图片(逗号分隔)',
  `landlord_reply` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '房东回复',
  `reply_time` datetime NULL DEFAULT NULL COMMENT '回复时间',
  `is_anonymous` tinyint NULL DEFAULT 0 COMMENT '是否匿名: 0-否 1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '房源评价表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for house_image
-- ----------------------------
DROP TABLE IF EXISTS `house_image`;
CREATE TABLE `house_image`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `img_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '图片URL',
  `img_type` tinyint NULL DEFAULT 1 COMMENT '图片类型: 1-室内图 2-户型图 3-小区图',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `file_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '文件ID',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7607 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '房源图片表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for payment_record
-- ----------------------------
DROP TABLE IF EXISTS `payment_record`;
CREATE TABLE `payment_record`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `pay_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '支付流水号',
  `bill_id` bigint NOT NULL COMMENT '账单ID',
  `agreement_id` bigint NOT NULL COMMENT '合同ID',
  `payer_id` bigint NOT NULL COMMENT '付款人ID',
  `payee_id` bigint NOT NULL COMMENT '收款人ID',
  `pay_amount` decimal(10, 2) NOT NULL COMMENT '支付金额',
  `pay_type` tinyint NULL DEFAULT 1 COMMENT '支付方式: 1-支付宝 2-微信 3-银行卡 4-现金',
  `trade_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '第三方交易号',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-待支付 1-已支付 2-已退款',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
  `is_deleted` tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_pay_no`(`pay_no` ASC) USING BTREE,
  INDEX `idx_bill`(`bill_id` ASC) USING BTREE,
  INDEX `idx_agreement`(`agreement_id` ASC) USING BTREE,
  INDEX `idx_payer`(`payer_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '支付记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for rent_bill
-- ----------------------------
DROP TABLE IF EXISTS `rent_bill`;
CREATE TABLE `rent_bill`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `bill_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '账单编号',
  `agreement_id` bigint NOT NULL COMMENT '合同ID',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `tenant_id` bigint NOT NULL COMMENT '租客ID',
  `landlord_id` bigint NOT NULL COMMENT '房东ID',
  `bill_month` varchar(7) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '账单月份: 2025-01',
  `bill_type` tinyint NULL DEFAULT 1 COMMENT '账单类型: 1-月租 2-押金 3-水电费 4-其他',
  `rent_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '租金金额',
  `water_fee` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '水费',
  `electric_fee` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '电费',
  `gas_fee` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '燃气费',
  `property_fee` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '物业费',
  `other_fee` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '其他费用',
  `other_remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '其他费用说明',
  `total_amount` decimal(10, 2) NOT NULL COMMENT '应付总金额',
  `paid_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '已付金额',
  `due_date` date NOT NULL COMMENT '应付日期',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '实际支付时间',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-待支付 1-已支付 2-已逾期 3-已作废',
  `remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '备注',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '业务关联ID（如报修工单ID）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `biz_id_key` bigint GENERATED ALWAYS AS (ifnull(`biz_id`,0)) STORED COMMENT 'biz_id 的索引键（NULL 视为 0）' NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_bill_no`(`bill_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_agreement_month_type_biz`(`agreement_id` ASC, `bill_month` ASC, `bill_type` ASC, `biz_id_key` ASC) USING BTREE,
  INDEX `idx_agreement`(`agreement_id` ASC) USING BTREE,
  INDEX `idx_tenant`(`tenant_id` ASC) USING BTREE,
  INDEX `idx_landlord`(`landlord_id` ASC) USING BTREE,
  INDEX `idx_bill_month`(`bill_month` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_due_date`(`due_date` ASC) USING BTREE,
  INDEX `idx_bill_due_status`(`due_date` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '租金账单表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for repair_order
-- ----------------------------
DROP TABLE IF EXISTS `repair_order`;
CREATE TABLE `repair_order`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `order_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '工单编号',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `agreement_id` bigint NULL DEFAULT NULL COMMENT '合同ID',
  `user_id` bigint NOT NULL COMMENT '报修人ID',
  `landlord_id` bigint NOT NULL COMMENT '房东ID',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '报修标题',
  `type` tinyint NULL DEFAULT 1 COMMENT '报修类型: 1-水电 2-家电 3-家具 4-门窗 5-其他',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '报修描述',
  `images` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '故障图片(逗号分隔)',
  `contact_phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '联系电话',
  `available_time` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '方便上门时间',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-待处理 1-处理中 2-已完成 3-已取消',
  `handle_remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '处理备注',
  `handle_time` datetime NULL DEFAULT NULL COMMENT '处理时间',
  `complete_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  `cost` decimal(10, 2) NULL DEFAULT NULL COMMENT '维修费用',
  `cost_bearer` tinyint NULL DEFAULT NULL COMMENT '费用承担: 1-房东 2-租客 3-共同',
  `score` tinyint NULL DEFAULT NULL COMMENT '服务评分',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE,
  INDEX `idx_landlord`(`landlord_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '报修工单表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_dict
-- ----------------------------
DROP TABLE IF EXISTS `sys_dict`;
CREATE TABLE `sys_dict`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父级ID(0为顶级字典)',
  `code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '字典编码',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '字典名称/值',
  `value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '字典值',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `style` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '样式标识(用于前端Tag颜色、图标等)',
  `remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '备注',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态: 0-禁用 1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_parent`(`parent_id` ASC) USING BTREE,
  INDEX `idx_code`(`code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 604 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '数据字典表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_log
-- ----------------------------
DROP TABLE IF EXISTS `sys_log`;
CREATE TABLE `sys_log`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '操作人账号',
  `module` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '操作模块',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '操作描述',
  `method` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '请求方法',
  `params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT '请求参数',
  `result` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT '返回结果',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态: 0-失败 1-成功',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT '错误信息',
  `time` bigint NULL DEFAULT NULL COMMENT '执行时长(ms)',
  `ip` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `user_agent` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '用户代理',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '操作日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_message
-- ----------------------------
DROP TABLE IF EXISTS `sys_message`;
CREATE TABLE `sys_message`  (
  `id` bigint NOT NULL COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '接收人ID',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '消息标题',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '消息内容',
  `type` tinyint NULL DEFAULT 1 COMMENT '类型: 1-系统通知 2-预约提醒 3-账单提醒 4-合同提醒 5-报修通知',
  `biz_type` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '关联业务类型',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '关联业务ID',
  `is_read` tinyint NULL DEFAULT 0 COMMENT '已读状态: 0-未读 1-已读',
  `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_read`(`user_id` ASC, `is_read` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '系统消息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_user
-- ----------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '用户名',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '密码(BCrypt加密)',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '昵称',
  `mobile` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '手机号',
  `email` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '邮箱',
  `avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '头像URL',
  `gender` tinyint NULL DEFAULT 0 COMMENT '性别: 0-未知 1-男 2-女',
  `id_card` varchar(18) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '身份证号',
  `real_name` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '真实姓名',
  `role` tinyint NOT NULL COMMENT '角色: 1-管理员 2-房东 3-租客',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态: 0-禁用 1-正常',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '最后登录IP',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除: 0-未删除 1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  INDEX `idx_mobile`(`mobile` ASC) USING BTREE,
  INDEX `idx_role_status`(`role` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2015 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for user_collection
-- ----------------------------
DROP TABLE IF EXISTS `user_collection`;
CREATE TABLE `user_collection`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_house`(`user_id` ASC, `house_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_uc_user_house`(`user_id` ASC, `house_id` ASC) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE,
  INDEX `idx_house`(`house_id` ASC) USING BTREE,
  INDEX `idx_uc_user_house`(`user_id` ASC, `house_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 157 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户收藏表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- View structure for v_house_appointment_conflict
-- ----------------------------
DROP VIEW IF EXISTS `v_house_appointment_conflict`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_house_appointment_conflict` AS select `h`.`id` AS `house_id`,`h`.`title` AS `house_title`,`h`.`status` AS `house_status`,`a`.`id` AS `appointment_id`,`a`.`appoint_no` AS `appoint_no`,`a`.`status` AS `appointment_status`,`a`.`user_id` AS `tenant_id`,`a`.`appoint_date` AS `appoint_date` from (`house` `h` join `appointment` `a` on((`h`.`id` = `a`.`house_id`))) where ((`h`.`status` = 2) and (`a`.`status` in (0,1)) and (`h`.`is_deleted` = 0) and (`a`.`is_deleted` = 0));

-- ----------------------------
-- View structure for v_merchant_order_stats
-- ----------------------------
DROP VIEW IF EXISTS `v_merchant_order_stats`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_merchant_order_stats` AS select `m`.`id` AS `merchant_id`,`m`.`merchant_name` AS `merchant_name`,count(`o`.`id`) AS `total_orders`,sum((case when (`o`.`status` = 5) then 1 else 0 end)) AS `completed_orders`,sum((case when (`o`.`pay_status` = 1) then `o`.`total_amount` else 0 end)) AS `total_revenue`,sum((case when (`o`.`pay_status` = 1) then `o`.`merchant_amount` else 0 end)) AS `merchant_revenue` from (`merchant` `m` left join `orders` `o` on((`m`.`id` = `o`.`merchant_id`))) group by `m`.`id`,`m`.`merchant_name`;

-- ----------------------------
-- View structure for v_repair_bill_missing
-- ----------------------------
DROP VIEW IF EXISTS `v_repair_bill_missing`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `v_repair_bill_missing` AS select `ro`.`id` AS `repair_order_id`,`ro`.`order_no` AS `order_no`,`ro`.`agreement_id` AS `agreement_id`,`ro`.`cost` AS `cost`,`ro`.`cost_bearer` AS `cost_bearer`,`ro`.`complete_time` AS `complete_time`,`ro`.`landlord_id` AS `landlord_id` from (`repair_order` `ro` left join `rent_bill` `rb` on(((`rb`.`biz_id` = `ro`.`id`) and (`rb`.`bill_type` = 4)))) where ((`ro`.`status` = 2) and (`ro`.`cost_bearer` in (2,3)) and (`ro`.`cost` is not null) and (`ro`.`cost` > 0) and (`rb`.`id` is null));

SET FOREIGN_KEY_CHECKS = 1;
