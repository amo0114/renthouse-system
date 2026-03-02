# 租房系统文件清理机制设计文档 (RabbitMQ + XXL-JOB)

本文档详细描述了本项目中实现的高可靠文件清理机制。该机制采用“实时延迟消息 + 定时任务兜底”的双重保障策略，旨在解决用户上传未提交（孤儿文件）、业务删除后残留（垃圾文件）等问题，确保 MinIO 存储资源的高效利用。

---

## 1. 核心设计思路

### 1.1 挑战与目标
在文件上传业务中，常见的垃圾文件产生场景包括：
1.  **孤儿文件**：用户上传图片后未提交表单，直接关闭浏览器。
2.  **业务删除**：用户更换头像、修改房源图片或删除房源后，旧文件需要清理。
3.  **数据一致性**：必须确保在数据库事务提交前，文件不被误删；且已绑定的业务文件绝不能被误删。

### 1.2 解决方案：双重保障策略

| 策略 | 组件 | 作用 | 延迟/周期 | 适用场景 |
| :--- | :--- | :--- | :--- | :--- |
| **实时清理** | **RabbitMQ** (延迟插件) | 精准、即时地清理垃圾文件，释放空间。 | **30秒** (删除缓冲)<br>**24小时** (上传检查) | 用户主动删除、更换图片；<br>上传后弃用。 |
| **兜底清理** | **XXL-JOB** | 防止 MQ 丢失、服务宕机导致的漏删。 | **每天凌晨 3:00** | 处理所有漏网之鱼（超时未绑定文件）。 |

---

## 2. 详细业务流程与时序图

### 2.1 场景一：上传图片但未提交（孤儿文件清理）
用户上传了图片，但最后放弃发布，成为“孤儿文件”。

```mermaid
sequenceDiagram
    participant User as 用户
    participant FileService as FileUploadService
    participant MQ as RabbitMQ (延迟24h)
    participant Listener as FileDeleteListener
    participant DB as 数据库
    participant MinIO as 文件存储

    User->>FileService: 1. 上传图片 (Upload)
    FileService->>MinIO: 2. 保存文件
    FileService->>DB: 3. 保存记录 (状态: TEMP/未绑定)
    FileService->>MQ: 4. 发送延迟消息 "Check ID:123" (header: x-delay=24h)
    FileService-->>User: 5. 返回 fileId

    Note over User, MQ: 用户直接关闭浏览器，未提交表单...

    MQ-->>Listener: 6. 24小时后消息送达
    Listener->>DB: 7. 查询文件状态
    DB-->>Listener: 状态仍为 TEMP/未绑定
    Listener->>MinIO: 8. 执行物理删除
    Listener->>DB: 9. 删除/更新记录
```

### 2.2 场景二：发布/保存房源（正常绑定）
用户上传图片并成功发布房源，文件状态流转为“已绑定”，豁免删除。

```mermaid
sequenceDiagram
    participant User as 用户
    participant HouseService as HouseServiceImpl
    participant FileService as FileUploadService
    participant MQ as RabbitMQ
    participant Listener as FileDeleteListener
    participant DB as 数据库

    User->>FileService: 1. 上传图片 (触发24h延迟检查)
    User->>HouseService: 2. 提交房源 (Publish)
    HouseService->>DB: 3. 保存房源信息
    HouseService->>FileService: 4. 调用 bindFiles(fileIds)
    FileService->>DB: 5. 更新状态为 BOUND (已绑定)

    Note over MQ, Listener: ...24小时过去了...

    MQ-->>Listener: 6. 消息送达 "Check ID:123"
    Listener->>DB: 7. 查询文件状态
    DB-->>Listener: 状态为 BOUND
    Listener->>Listener: 8. 发现已绑定，跳过删除，流程结束。
```

### 2.3 场景三：编辑/删除房源（垃圾回收）
房东删除了房源，或者在编辑时替换了旧图片。

```mermaid
sequenceDiagram
    participant User as 房东
    participant HouseService as HouseServiceImpl
    participant FileService as FileUploadService
    participant MQ as RabbitMQ (延迟30s)
    participant Listener as FileDeleteListener
    participant DB as 数据库
    participant MinIO as 文件存储

    User->>HouseService: 1. 删除房源 / 替换图片
    HouseService->>DB: 2. 逻辑删除房源 / 解除旧图关联
    HouseService->>FileService: 3. 调用 removeFileAsync(oldFileId)
    FileService->>DB: 4. 标记状态 TO_DELETE (待删除)
    FileService->>MQ: 5. 发送延迟消息 "Delete ID:123" (delay=30s)
    
    Note over HouseService, MQ: 30秒缓冲，避开数据库事务回滚风险

    MQ-->>Listener: 6. 消息送达
    Listener->>DB: 7. 查询状态
    DB-->>Listener: 状态为 TO_DELETE
    Listener->>MinIO: 8. 物理删除
    Listener->>DB: 9. 彻底删除记录
```

### 2.4 场景四：XXL-JOB 兜底（最后防线）
假设 RabbitMQ 服务故障或消息丢失，XXL-JOB 定期扫描清理。

```mermaid
sequenceDiagram
    participant Job as XXL-JOB
    participant Task as FileOrphanCleanupTask
    participant DB as 数据库
    participant MinIO as 文件存储

    Job->>Task: 1. 每天凌晨3点触发 (Cron: 0 0 3 * * ?)
    Task->>DB: 2. 分页查询: 状态 IN (TEMP, TO_DELETE) AND 创建时间 < 25小时前
    DB-->>Task: 3. 返回遗留文件列表
    
    loop 遍历文件
        Task->>MinIO: 4. 物理删除
        Task->>DB: 5. 彻底删除记录
        Task->>Job: 6. 记录清理日志
    end
```

# 房源浏览量统计系统设计 (Async + Write-Behind)

本模块旨在解决高并发场景下的浏览量统计（PV/UV）问题。若采用“每次访问直接写库”的方案，在流量高峰期会对数据库造成巨大压力。
因此，本项目采用 **“RabbitMQ 异步消峰 + Redis 实时聚合 + XXL-JOB 定时落库”** 的架构，实现高性能、低延迟的浏览量统计。

## 1. 核心流程时序图

### 1.1 实时浏览与缓存更新流程
用户访问房源详情页时触发，全程异步，不阻塞主业务。

```mermaid
sequenceDiagram
    participant User as 用户
    participant API as HouseServiceImpl
    participant MQ as RabbitMQ
    participant Consumer as HouseViewConsumer
    participant Redis as Redis Cache

    User->>API: 1. 请求房源详情 (getDetail)
    API->>Redis: 2. 查询房源缓存
    alt 缓存命中
        Redis-->>API: 返回 JSON
    else 缓存未命中
        API->>DB: 查询数据库
        API->>Redis: 写入缓存
    end
    
    API->>API: 3. 异步调用 asyncRecordView()
    Note right of API: 仅发送消息，快速返回

    API->>MQ: 4. 发送消息 {houseId, userId}
    API-->>User: 5. 返回房源详情

    MQ-->>Consumer: 6. 消息投递
    Consumer->>Redis: 7. setIfAbsent(view_limit:hid:uid, 24h)
    alt 设置成功 (24h内首次访问)
        Consumer->>Redis: 8. INCR view_delta:hid (增量+1)
        Consumer->>Redis: 9. SADD sync_set hid (加入待同步集合)
        Note right of Consumer: 只有有效UV才会增加计数
    else 设置失败 (重复访问)
        Consumer->>Consumer: 忽略
    end
```

### 1.2 数据落库流程 (Write-Behind Pattern)
通过 XXL-JOB 定时将 Redis 中的增量数据同步回 MySQL，降低 DB 写频次。

```mermaid
sequenceDiagram
    participant Job as XXL-JOB
    participant Task as HouseViewSyncJob
    participant Redis as Redis Cache
    participant DB as MySQL Database

    Job->>Task: 1. 触发同步任务 (每10分钟/每小时)
    Task->>Redis: 2. SMEMBERS sync_set (获取变动房源ID)
    Redis-->>Task: 返回 [101, 102, 105...]
    
    loop 遍历每个 houseId
        Task->>Redis: 3. GETDEL view_delta:101 (获取并删除增量)
        Note right of Task: GETDEL 保证原子性，防止丢失新写入的数据
        
        alt 增量 > 0
            Task->>DB: 4. UPDATE house SET view_count = view_count + delta WHERE id = 101
        end
        
        Task->>Redis: 5. SREM sync_set 101 (从集合移除)
    end
    
    Task->>Job: 6. 同步完成
```

## 2. 设计亮点

# 预约模块补充设计

## 1. 预约表 DDL 与索引建议

说明：以下为建议版本，字段以当前 `Appointment` 实体为基础；如需数据库强约束，请结合实际业务与迁移计划调整。

```sql
CREATE TABLE `appointment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `appoint_no` varchar(32) NOT NULL COMMENT '预约编号',
  `house_id` bigint NOT NULL COMMENT '房源ID',
  `user_id` bigint NOT NULL COMMENT '预约人ID',
  `landlord_id` bigint NOT NULL COMMENT '房东ID',
  `appoint_date` date NOT NULL COMMENT '预约日期',
  `appoint_start` datetime NOT NULL COMMENT '预约开始时间',
  `appoint_end` datetime NOT NULL COMMENT '预约结束时间',
  `appoint_time` varchar(64) DEFAULT NULL COMMENT '预约时段文本',
  `time_slot_code` varchar(20) NOT NULL COMMENT '时间段编码',
  `time_slot_text` varchar(20) DEFAULT NULL COMMENT '时间段文案',
  `contact_name` varchar(32) NOT NULL COMMENT '联系人姓名',
  `contact_phone` varchar(20) NOT NULL COMMENT '联系人手机号',
  `message` varchar(255) DEFAULT NULL COMMENT '留言备注',
  `status` tinyint NOT NULL COMMENT '状态:0待确认1已确认2已取消3已完成4已爽约',
  `cancel_reason` varchar(255) DEFAULT NULL COMMENT '取消原因',
  `cancel_by` tinyint DEFAULT NULL COMMENT '取消方:1租客2房东',
  `complete_time` datetime DEFAULT NULL COMMENT '完成时间',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `is_deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_house_date` (`house_id`, `appoint_date`),
  KEY `idx_landlord_date` (`landlord_id`, `appoint_date`),
  KEY `idx_contact_phone` (`contact_phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预约看房表';
```

唯一索引建议（可选）：
1) 业务层校验：已实现 “同一房源同一时间段仅允许 1 个有效预约（待确认/已确认）”；
2) 若需数据库强约束，可新增 `active_flag` 字段（仅有效预约为 1，其它置 NULL），并建立唯一索引：
   `UNIQUE KEY uk_house_date_slot_active (house_id, appoint_date, time_slot_code, active_flag)`；
   由于 MySQL 允许多个 NULL，历史取消记录不会冲突。

## 2. 预约流程时序图

```mermaid
sequenceDiagram
    participant Tenant as 租客(H5)
    participant Landlord as 房东(H5)
    participant API as AppointmentController
    participant Service as AppointmentService
    participant DB as 数据库

    Tenant->>API: 创建预约 /appointment/create
    API->>Service: 校验房源/时间/冲突
    Service->>DB: 插入预约(待确认)
    DB-->>Service: OK
    Service-->>API: 返回预约ID
    API-->>Tenant: 预约提交成功

    Landlord->>API: 查询房东预约 /appointment/landlordPage
    API->>Service: 分页查询
    Service->>DB: 查询预约列表
    DB-->>Service: 预约记录
    Service-->>API: 返回列表
    API-->>Landlord: 展示待确认预约

    Landlord->>API: 确认预约 /appointment/confirm/{id}
    API->>Service: 校验权限与状态
    Service->>DB: 更新状态为已确认
    DB-->>Service: OK
    Service-->>API: 返回成功
    API-->>Landlord: 确认成功

    Tenant->>API: 取消预约 /appointment/cancel/{id}
    API->>Service: 校验权限/状态/2小时限制
    Service->>DB: 更新状态为已取消
    DB-->>Service: OK
    Service-->>API: 返回成功
    API-->>Tenant: 取消成功
```

1.  **极速响应**：主接口 `getDetail` 仅需发送 MQ 消息，耗时极短（<5ms），不会因为统计逻辑导致页面加载变慢。
2.  **削峰填谷**：RabbitMQ 充当缓冲区，即使突发万级 QPS，消费端也可以按照自己的节奏处理，保护 Redis 和 DB。
3.  **智能去重**：利用 Redis `setIfAbsent` (SETNX) 实现 24 小时内的 UV 精准去重。
4.  **写合并 (Write-Behind)**：将 N 次数据库写操作合并为 1 次。例如某房源 1 小时内被访问 1000 次，传统方案写库 1000 次，本方案仅写库 1 次（view_count += 1000）。

---

## 3. 部署与配置

### 3.1 RabbitMQ
无需特殊插件，使用默认 Direct/Topic Exchange 即可。
*   Exchange: `house.exchange`
*   Queue: `house.view.queue`
*   RoutingKey: `house.view.routing`

### 3.2 XXL-JOB
需要在 Admin 控制台配置同步任务：
*   **AppName**: `rent-house-backend`
*   **JobHandler**: `houseViewSyncJob`
*   **Cron**: `0 0/10 * * * ?` (建议每 10-30 分钟执行一次)


# 房源收藏系统设计 (DB + Redis Cache)

本模块描述了用户收藏、取消收藏及收藏量展示的业务逻辑。该设计采用 **“数据库权威存储 + Redis 计数同步”** 的模式，既保证了数据的强一致性（不会丢收藏），又能在高频读取场景下提供高性能的计数查询。

## 1. 核心流程时序图

### 1.1 场景一：进入房源详情（读时回填 + 缓存优先）
用户进入房源详情页时，系统优先查 Redis 详情缓存。若缓存未命中，查 DB 并回填 Redis，同时**同步校准** Redis 中的收藏计数器。

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户
    participant FE as 前端
    participant API as 房源API
    participant R as Redis
    participant DB as MySQL

    U->>FE: 打开房源详情页
    FE->>API: GET /house/{id}
    API->>R: GET rent:house:detail:{id}
    
    alt 缓存命中
        R-->>API: 返回 JSON
        API-->>FE: 返回 HouseDetailVO
    else 缓存未命中
        API->>DB: SELECT * FROM house
        DB-->>API: House实体 (含 collect_count)
        
        par 回填操作
            API->>R: SETNX rent:house:collect_cnt:{id} (回填计数)
            API->>R: SET rent:house:detail:{id} (写入详情缓存)
        end
        
        API-->>FE: 返回 HouseDetailVO
    end
```

### 1.2 场景二：用户收藏（幂等写入 + 事务同步）
用户点击收藏按钮。此操作为同步写操作，利用 `ON DUPLICATE KEY UPDATE` 保证幂等性，并使用事务同步管理器确保 Redis 更新滞后于 DB 事务提交。

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户
    participant API as 后端(API)
    participant DB as MySQL
    participant R as Redis

    U->>API: POST /favorites/{houseId}
    
    rect rgb(240, 248, 255)
        Note right of API: 开启 DB 事务
        API->>DB: INSERT ... ON DUPLICATE KEY UPDATE is_deleted=0
        DB-->>API: affected_rows (1=新增, 2=恢复, 0=重复)
        
        alt affected > 0 (新增或恢复)
            API->>DB: UPDATE house SET collect_count = collect_count + 1
            Note right of API: 注册事务提交后钩子
        end
        Note right of API: 提交 DB 事务
    end

    opt 事务提交成功后 (AfterCommit)
        API->>R: INCR rent:house:collect_cnt:{id}
        API->>R: SADD user:favorites:{uid} {houseId}
        API->>R: DEL rent:house:detail:{id} (清除详情缓存)
    end
    
    API-->>U: 返回成功
```

### 1.3 场景三：用户取消收藏
用户取消收藏。

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户
    participant API as 后端(API)
    participant DB as MySQL
    participant R as Redis

    U->>API: DELETE /favorites/{houseId}
    
    rect rgb(240, 248, 255)
        Note right of API: 开启 DB 事务
        API->>DB: UPDATE user_collection SET is_deleted=1 WHERE ...
        DB-->>API: rows (1=删除成功, 0=不存在)
        
        alt rows > 0 (确实取消了)
            API->>DB: UPDATE house SET collect_count = collect_count - 1 (Check > 0)
            Note right of API: 注册事务提交后钩子
        end
        Note right of API: 提交 DB 事务
    end

    opt 事务提交成功后 (AfterCommit)
        API->>R: DECR rent:house:collect_cnt:{id}
        API->>R: SREM user:favorites:{uid} {houseId}
        API->>R: DEL rent:house:detail:{id}
    end
    
    API-->>U: 返回成功
```

## 2. 设计亮点

1.  **强一致性保障**：
    *   **幂等设计**：利用 MySQL `ON DUPLICATE KEY UPDATE` 语法完美处理“收藏 -> 取消 -> 再收藏”的反复操作场景，避免唯一键冲突异常。
    *   **事务同步**：利用 Spring `TransactionSynchronizationManager` 确保只有在 DB 事务完全提交后，才去更新 Redis。防止因 DB 回滚导致的缓存脏数据。
2.  **读写策略 (Read-Through + Write-Through)**：
    *   **写**：同步写 DB，成功后同步更新 Redis。
    *   **读**：`getDetail` 接口实现了“缓存回填”机制。若 Redis 中缺少计数器 Key，会利用 DB 中的真实数据进行初始化（`SETNX`），防止计数器从 0 开始导致的严重偏差。
3.  **高可用性**：
    *   即使 Redis 宕机，主业务流程（收藏/取消）仅会记录错误日志而不中断，保证核心业务可用。
    *   收藏计数器采用**永久存储**策略（配合 LRU 淘汰），避免热点房源数据频繁回源。

# 在线聊天系统设计 (IM + Persistence)

本模块描述了在线聊天（即时通讯）系统的核心实现逻辑。系统采用 **“模式B（按人会话 + 消息携带房源上下文）”** 的架构，支持消息持久化、读扩散游标、业务卡片关联以及高性能的会话列表展示。

## 1. 核心业务流程时序图

### 1.1 从房源详情页发起聊天（创建/获取会话 + 自动发送房源卡片）
当租客点击“联系房东”时，系统自动建立（或找回）会话，并默认发送一张当前房源的卡片。

```mermaid
sequenceDiagram
autonumber
actor Tenant as 租客端(H5)
participant API as 后端API(Spring Boot)
participant DB as MySQL
participant WS as WebSocket/STOMP
actor Landlord as 房东端(Admin/H5)

Tenant->>API: POST /chat/session/start?landlordId&houseId
API->>DB: SELECT session WHERE tenant_id=? AND landlord_id=? AND is_deleted=0
alt 已存在会话
  DB-->>API: session(id, version, last_msg_id...)
else 不存在会话
  API->>DB: INSERT chat_session(id, tenant_id, landlord_id, last_house_id=houseId,...)
  DB-->>API: OK
end

API->>DB: INSERT chat_message(type=3房源卡片, house_id=houseId, biz_type=HOUSE, biz_id=houseId, client_msg_id=UUID)
API->>DB: UPDATE chat_session SET last_house_id=houseId, last_msg_*, landlord_unread_count+1, landlord_deleted=0, version=version+1 WHERE id=? AND version=?
DB-->>API: OK

API->>WS: SEND /user/{landlordId}/queue/chat NEW_MSG(sessionId,msg)
WS-->>Landlord: 推送房源卡片消息
API-->>Tenant: 返回 sessionId + 首条消息
```

### 1.2 发送普通消息（幂等、防重、未读数、快照更新）
核心发送逻辑，确保在弱网环境下不丢消息且不重复发送。

```mermaid
sequenceDiagram
autonumber
actor Sender as 发送方(租客/房东)
participant API as 后端API
participant DB as MySQL
participant WS as WebSocket/STOMP
actor Receiver as 接收方

Sender->>API: POST /chat/message/send {sessionId, clientMsgId, contentType, content, houseId?, fileId?, bizType?, bizId?}
API->>DB: INSERT chat_message(..., client_msg_id=clientMsgId)  %% uk_client_msg 防重
alt 重复发送(幂等命中)
  DB-->>API: DUPLICATE KEY(忽略/返回已存在msgId)
  API-->>Sender: 返回已存在消息结果(幂等成功)
else 新消息入库成功
  DB-->>API: OK
  API->>DB: UPDATE chat_session SET last_msg_*, last_house_id=IF(houseId!=null,houseId,last_house_id), receiver_unread_count+1, receiver_deleted=0, version=version+1 WHERE id=? AND version=?
  DB-->>API: OK
  API->>WS: PUSH NEW_MSG to Receiver (user queue)
  WS-->>Receiver: 实时收到消息
  API-->>Sender: 返回 msgId/createTime
end
```

### 1.3 进入会话标记已读（读进度 read_msg_id + 未读清零 + 已读回执）
采用“读扩散”模式，通过移动已读游标来管理未读状态。

```mermaid
sequenceDiagram
autonumber
actor User as 当前用户
participant API as 后端API
participant DB as MySQL
participant WS as WebSocket/STOMP
actor Peer as 对端用户

User->>API: POST /chat/session/read {sessionId}
API->>DB: UPDATE chat_session SET my_read_msg_id=last_msg_id, my_unread_count=0, version=version+1 WHERE id=? AND is_deleted=0
DB-->>API: OK

opt 可选：为了“已读回执”展示，批量更新 message.is_read(不做也行)
  API->>DB: UPDATE chat_message SET is_read=1, read_time=NOW() WHERE session_id=? AND to_user_id=? AND id<=last_msg_id AND is_read=0
  DB-->>API: OK
end

API->>WS: PUSH READ_EVENT {sessionId, readMsgId=last_msg_id} to Peer
WS-->>Peer: 对端看到“已读到xx”
API-->>User: OK
```

### 1.4 撤回消息（只改标志位，不改 content；并刷新会话快照）
支持撤回功能，若撤回的是最后一条消息，系统会自动寻找前一条正常消息来回退会话快照。

```mermaid
sequenceDiagram
autonumber
actor Sender as 撤回方
participant API as 后端API
participant DB as MySQL
participant WS as WebSocket/STOMP
actor Peer as 对端

Sender->>API: POST /chat/message/recall {sessionId, msgId}
API->>DB: UPDATE chat_message SET is_recalled=1, recall_time=NOW() WHERE id=? AND session_id=? AND from_user_id=?
DB-->>API: OK

opt 如果撤回的是会话最后一条消息，则回退会话快照
  API->>DB: SELECT id, content, content_type, from_user_id, create_time FROM chat_message WHERE session_id=? AND is_recalled=0 ORDER BY id DESC LIMIT 1
  DB-->>API: lastNormalMsg / or null
  API->>DB: UPDATE chat_session SET last_msg_*=lastNormalMsg(或清空), version=version+1 WHERE id=?
  DB-->>API: OK
end

API->>WS: PUSH RECALL_EVENT {sessionId, msgId} to Peer
WS-->>Peer: 客户端将该消息显示为“对方撤回了一条消息”
API-->>Sender: OK
```

### 1.5 发送图片消息（结合文件清理机制）
图片消息需配合 `file_detail` 状态机，确保文件的生命周期受到严格管理。

```mermaid
sequenceDiagram
autonumber
actor Sender as 发送方
participant API as 后端API
participant DB as MySQL
participant OSS as MinIO/OSS
participant WS as WebSocket
actor Receiver as 接收方

Sender->>API: POST /file/upload (得到 file_id + url, file_detail=TEMP)
API->>OSS: 上传文件
OSS-->>API: url
API->>DB: INSERT file_detail(status=TEMP, id=file_id, url,...)
DB-->>API: OK
API-->>Sender: 返回 file_id + url

Sender->>API: POST /chat/message/send (type=2, file_id, content=JSON(url,w,h,...), house_id?)
API->>DB: INSERT chat_message(..., file_id=..., content_type=2)
API->>DB: UPDATE file_detail SET status=BOUND, object_type='CHAT_MESSAGE', object_id=msgId WHERE id=file_id AND status=TEMP
API->>DB: UPDATE chat_session SET last_msg_*, unread+1, version+1 ...
DB-->>API: OK

API->>WS: PUSH NEW_MSG(图片) to Receiver
WS-->>Receiver: 实时展示图片消息
API-->>Sender: OK
```

## 2. 设计亮点

1.  **高性能游标机制**：通过 Session 表的 `read_msg_id` 管理已读进度，极大降低了更新 `chat_message` 表的频率。
2.  **业务强关联**：消息支持 `house_id` 上下文，方便在不同业务场景下追溯聊天历史。
3.  **快照同步**：Session 表冗余最后一条消息快照，实现会话列表的秒级加载。
4.  **严格幂等**：客户端 ID 结合唯一索引，彻底杜绝重试导致的重复消息。
5.  **文件一致性**：整合 `file_detail` 状态机，确保聊天图片不会被当作孤儿文件误删。
