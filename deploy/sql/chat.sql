SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =========================================================
-- A. 聊天会话表 (chat_session)  - 模式B：按人唯一会话
-- =========================================================
DROP TABLE IF EXISTS `chat_session`;
CREATE TABLE `chat_session` (
  `id` bigint NOT NULL COMMENT '主键ID(雪花/发号器)',

  `tenant_id` bigint NOT NULL COMMENT '租客ID(sys_user.id)',
  `landlord_id` bigint NOT NULL COMMENT '房东ID(sys_user.id)',

  -- 最近上下文房源：仅用于展示/默认上下文，不参与唯一键
  `last_house_id` bigint DEFAULT NULL COMMENT '最近关联房源ID(house.id)',

  -- 最后消息快照
  `last_msg_id` bigint NOT NULL DEFAULT 0 COMMENT '最后一条消息ID',
  `last_msg_content` varchar(200) DEFAULT NULL COMMENT '最后消息摘要(前200字)',
  `last_msg_type` tinyint NOT NULL DEFAULT 1 COMMENT '最后消息类型:1-文字 2-图片 3-房源卡片 4-系统消息',
  `last_msg_sender_id` bigint DEFAULT NULL COMMENT '最后消息发送者ID',
  `last_msg_time` datetime DEFAULT NULL COMMENT '最后消息时间(冗余展示用)',

  -- 读进度(真相)：用于未读与已读回执计算
  `tenant_read_msg_id` bigint NOT NULL DEFAULT 0 COMMENT '租客已读到的消息ID',
  `landlord_read_msg_id` bigint NOT NULL DEFAULT 0 COMMENT '房东已读到的消息ID',

  -- 未读数(冗余缓存)：允许偶尔不准，打开会话强校准
  `tenant_unread_count` int NOT NULL DEFAULT 0 COMMENT '租客未读数',
  `landlord_unread_count` int NOT NULL DEFAULT 0 COMMENT '房东未读数',

  -- 双方独立删除/隐藏
  `tenant_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '租客删除:0-否 1-是',
  `landlord_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '房东删除:0-否 1-是',

  -- 乐观锁：防并发更新丢失
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

  -- 会话状态
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '会话状态:0-已关闭 1-活跃',

  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除:0-否 1-是',

  PRIMARY KEY (`id`),

  -- 模式B核心：同一租客与同一房东永远一个会话
  UNIQUE KEY `uk_pair` (`tenant_id`, `landlord_id`),

  -- 列表查询
  KEY `idx_tenant_list` (`tenant_id`, `tenant_deleted`, `status`, `last_msg_id` DESC),
  KEY `idx_landlord_list` (`landlord_id`, `landlord_deleted`, `status`, `last_msg_id` DESC),
  KEY `idx_last_house` (`last_house_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='聊天会话表(模式B：按人会话)' ROW_FORMAT=Dynamic;


-- =========================================================
-- B. 聊天消息表 (chat_message) - Context/Content 双轨
--   - house_id = 上下文(聊哪套房)
--   - biz_type/biz_id = 内容本体(这条消息是什么业务)
-- =========================================================
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message` (
  `id` bigint NOT NULL COMMENT '主键ID(雪花ID，适合游标分页)',

  `session_id` bigint NOT NULL COMMENT '所属会话ID(chat_session.id)',
  `from_user_id` bigint NOT NULL COMMENT '发送人ID(sys_user.id；系统消息可用0)',
  `to_user_id` bigint NOT NULL COMMENT '接收人ID(sys_user.id)',

  -- 幂等防重
  `client_msg_id` varchar(64) NOT NULL COMMENT '客户端消息ID(UUID/雪花ID)',

  `content_type` tinyint NOT NULL DEFAULT 1 COMMENT '内容类型:1-文字 2-图片 3-房源卡片 4-系统/业务消息',
  `content` text NOT NULL COMMENT '消息内容(文字/JSON)',

  -- Context：上下文房源（推荐：只要聊的是这套房都填）
  `house_id` bigint DEFAULT NULL COMMENT '上下文房源ID(house.id)',

  -- 文件关联（对接 file_detail）
  `file_id` varchar(32) DEFAULT NULL COMMENT '关联 file_detail.id(type=2/文件类时使用)',

  -- Content：业务关联（卡片/系统消息跳转）
  `biz_type` varchar(30) DEFAULT NULL COMMENT '业务类型:HOUSE/APPOINTMENT/AGREEMENT/REPAIR/BILL等',
  `biz_id` bigint DEFAULT NULL COMMENT '业务ID',

  -- 服务端投递状态：便于排障/重试（可选但很实用）
  `server_status` tinyint NOT NULL DEFAULT 1 COMMENT '服务端状态:1-已入库 2-已投递 3-投递失败',

  -- 已读：仅用于展示回执，不作为未读真相
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '已读状态:0-未读 1-已读',
  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',

  -- 撤回：推荐只改标志位，不改 content
  `is_recalled` tinyint NOT NULL DEFAULT 0 COMMENT '是否撤回:0-否 1-是',
  `recall_time` datetime DEFAULT NULL COMMENT '撤回时间',

  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除:0-否 1-是(风控/后台删除)',

  PRIMARY KEY (`id`),

  -- 核心：游标分页
  KEY `idx_session_id` (`session_id`, `id` DESC),

  -- 核心：幂等
  UNIQUE KEY `uk_client_msg` (`session_id`, `from_user_id`, `client_msg_id`),

  -- 常用过滤/跳转
  KEY `idx_house_id` (`house_id`),
  KEY `idx_biz` (`biz_type`, `biz_id`),
  KEY `idx_file` (`file_id`),

  -- 后台流水/离线补拉
  KEY `idx_to_user_ctime` (`to_user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
COMMENT='聊天消息表(模式B：上下文房源+业务关联)' ROW_FORMAT=Dynamic;

SET FOREIGN_KEY_CHECKS = 1;
