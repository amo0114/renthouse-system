# AI 聊天记录异步落库 — 实施任务书

> 目标：将 AI 对话数据从"纯 Redis 短期存储"升级为"Redis 热缓存 + RabbitMQ 异步事件 + MySQL 冷持久"三层架构，实现聊天记录永久保存、Redis 过期后可从 MySQL 回填。

---

## 一、架构总览

```
用户提问 → AI 回复
    ↓
RedisChatMemory.add()  ── 同步写 Redis（不变）
    ↓                      ↓（新增）
    ↓               发 MQ: AI_MESSAGE_PERSIST
    ↓                      ↓
    ↓               AiMessageArchiveConsumer → INSERT ai_message（幂等）
    ↓
AiChatServiceImpl.touchSessionMeta()
    ↓
AiSessionServiceImpl.touchSession()  ── 同步更新 Redis Hash/ZSet（不变）
    ↓                                    ↓（新增）
    ↓                             发 MQ: AI_SESSION_UPSERT
    ↓                                    ↓
    ↓                             AiSessionArchiveConsumer → UPSERT ai_conversation（幂等）

读历史消息（pageMessages）:
    先查 Redis → 有数据直接返回
              → Redis 过期 → 查 MySQL → 回填 Redis 最近50条 → 返回

读会话列表（listSessions）:
    先查 Redis ZSet → 有数据直接返回
                   → Redis 过期 → 查 MySQL → 回填 Redis → 返回
```

---

## 二、最终表结构（DDL）

```sql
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
```

---

## 三、任务拆解与实施步骤

### 任务 1：建表 & SQL 脚本

**文件**：`deploy/sql/upgrade/20260226_ai_chat_archive.sql`

将上方 DDL 写入升级脚本，在开发环境执行。

---

### 任务 2：MQ 常量定义

**文件**：`MqConstants.java`

在 `MqConstants` 接口末尾新增 AI 落库专用常量：

```java
/* ===================== AI 聊天落库 ===================== */
String AI_EXCHANGE          = "ai.exchange";
String AI_MSG_PERSIST_QUEUE = "ai.message.persist.queue";
String AI_MSG_PERSIST_KEY   = "ai.message.persist";
String AI_SESSION_UPSERT_QUEUE = "ai.session.upsert.queue";
String AI_SESSION_UPSERT_KEY   = "ai.session.upsert";
```

> 使用独立 DirectExchange `ai.exchange`，与通知模块解耦。

---

### 任务 3：MQ 消息体 DTO

**位置**：`modules/ai/dto/`

#### 3.1 AiMessagePersistDTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiMessagePersistDTO implements Serializable {
    private Long userId;
    private String sessionId;      // 不含 userId 前缀
    private String messageUid;     // 幂等键，生产端生成 UUID
    private String role;           // USER / ASSISTANT / SYSTEM
    private String contentType;    // text（默认）
    private String content;
    private Integer tokensUsed;    // assistant 时可填，一期可为 null
    private String modelName;      // 一期可为 null
    private String requestId;      // 一期可为 null
    private String finishReason;   // 一期可为 null
}
```

#### 3.2 AiSessionUpsertDTO

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiSessionUpsertDTO implements Serializable {
    private Long userId;
    private String sessionId;
    private String title;
    private String lastPreview;
    private Integer msgCount;
    private LocalDateTime lastActiveAt;
    private Boolean deleted;       // false=正常, true=软删
}
```

---

### 任务 4：Publisher（生产者）

**位置**：`modules/ai/publisher/`（新建包，AI 模块内聚）

#### 4.1 AiMessageArchivePublisher

```java
@Component
@RequiredArgsConstructor
public class AiMessageArchivePublisher {
    private final RabbitTemplate rabbitTemplate;

    public void publish(AiMessagePersistDTO dto) {
        rabbitTemplate.convertAndSend(
            MqConstants.AI_EXCHANGE,
            MqConstants.AI_MSG_PERSIST_KEY,
            dto
        );
    }
}
```

#### 4.2 AiSessionArchivePublisher

```java
@Component
@RequiredArgsConstructor
public class AiSessionArchivePublisher {
    private final RabbitTemplate rabbitTemplate;

    public void publish(AiSessionUpsertDTO dto) {
        rabbitTemplate.convertAndSend(
            MqConstants.AI_EXCHANGE,
            MqConstants.AI_SESSION_UPSERT_KEY,
            dto
        );
    }
}
```

---

### 任务 5：Entity & Mapper

**位置**：`modules/ai/entity/`、`modules/ai/mapper/`

#### 5.1 AiConversation（继承 BaseEntity）

```java
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("ai_conversation")
public class AiConversation extends BaseEntity {
    private Long userId;
    private String sessionId;
    private String title;
    private String lastPreview;
    private Integer msgCount;
    private LocalDateTime lastActiveAt;
}
```

#### 5.2 AiMessage（继承 BaseEntity）

```java
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("ai_message")
public class AiMessage extends BaseEntity {
    private Long userId;
    private String sessionId;
    private String messageUid;
    private String role;
    private String contentType;
    private String content;
    private Integer tokensUsed;
    private String modelName;
    private String requestId;
    private String finishReason;
}
```

#### 5.3 Mapper

```java
@Mapper
public interface AiConversationMapper extends BaseMapper<AiConversation> {
}

@Mapper
public interface AiMessageMapper extends BaseMapper<AiMessage> {
}
```

#### 5.4 Mapper XML

在 `resources/mapper/ai/` 下新建：
- `AiConversationMapper.xml`（空壳，后续 Cache-Aside 阶段可能加自定义 SQL）
- `AiMessageMapper.xml`（空壳）

---

### 任务 6：Consumer（消费者）— 幂等落库

**位置**：`modules/ai/listener/`

#### 6.1 AiMessageArchiveConsumer

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class AiMessageArchiveConsumer {

    private final AiMessageMapper aiMessageMapper;

    @RabbitListener(bindings = @QueueBinding(
        value = @Queue(name = MqConstants.AI_MSG_PERSIST_QUEUE, durable = "true"),
        exchange = @Exchange(name = MqConstants.AI_EXCHANGE, type = ExchangeTypes.DIRECT),
        key = MqConstants.AI_MSG_PERSIST_KEY
    ))
    public void onMessage(AiMessagePersistDTO dto) {
        try {
            AiMessage entity = new AiMessage();
            entity.setUserId(dto.getUserId());
            entity.setSessionId(dto.getSessionId());
            entity.setMessageUid(dto.getMessageUid());
            entity.setRole(dto.getRole());
            entity.setContentType(dto.getContentType() != null ? dto.getContentType() : "text");
            entity.setContent(dto.getContent());
            entity.setTokensUsed(dto.getTokensUsed());
            entity.setModelName(dto.getModelName());
            entity.setRequestId(dto.getRequestId());
            entity.setFinishReason(dto.getFinishReason());
            aiMessageMapper.insert(entity);
        } catch (DuplicateKeyException e) {
            // 幂等：唯一键冲突 = 重复消费，视为成功
            log.info("AI message duplicate, skip. uid={}", dto.getMessageUid());
        } catch (Exception e) {
            log.error("AI message persist failed, dto={}", dto, e);
            throw e; // 抛出让 MQ 重试
        }
    }
}
```

**关键点**：
- `DuplicateKeyException` 来自 `org.springframework.dao`
- 捕获后 ack，不重试；其他异常抛出触发 MQ 重试

#### 6.2 AiSessionArchiveConsumer

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class AiSessionArchiveConsumer {

    private final AiConversationMapper aiConversationMapper;

    @RabbitListener(bindings = @QueueBinding(
        value = @Queue(name = MqConstants.AI_SESSION_UPSERT_QUEUE, durable = "true"),
        exchange = @Exchange(name = MqConstants.AI_EXCHANGE, type = ExchangeTypes.DIRECT),
        key = MqConstants.AI_SESSION_UPSERT_KEY
    ))
    public void onMessage(AiSessionUpsertDTO dto) {
        try {
            // 先查是否已存在
            LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<AiConversation>()
                .eq(AiConversation::getUserId, dto.getUserId())
                .eq(AiConversation::getSessionId, dto.getSessionId());
            AiConversation existing = aiConversationMapper.selectOne(wrapper);

            if (existing == null) {
                // INSERT
                AiConversation entity = new AiConversation();
                entity.setUserId(dto.getUserId());
                entity.setSessionId(dto.getSessionId());
                entity.setTitle(dto.getTitle());
                entity.setLastPreview(dto.getLastPreview());
                entity.setMsgCount(dto.getMsgCount());
                entity.setLastActiveAt(dto.getLastActiveAt());
                aiConversationMapper.insert(entity);
            } else {
                // UPDATE（只更新变化字段）
                LambdaUpdateWrapper<AiConversation> update = new LambdaUpdateWrapper<AiConversation>()
                    .eq(AiConversation::getId, existing.getId())
                    .set(AiConversation::getTitle, dto.getTitle())
                    .set(AiConversation::getLastPreview, dto.getLastPreview())
                    .set(AiConversation::getMsgCount, dto.getMsgCount())
                    .set(AiConversation::getLastActiveAt, dto.getLastActiveAt());
                if (dto.getDeleted() != null) {
                    update.set(AiConversation::getIsDeleted, dto.getDeleted() ? (byte) 1 : (byte) 0);
                }
                aiConversationMapper.update(null, update);
            }
        } catch (DuplicateKeyException e) {
            log.info("AI session upsert duplicate, skip. userId={}, sessionId={}", dto.getUserId(), dto.getSessionId());
        } catch (Exception e) {
            log.error("AI session upsert failed, dto={}", dto, e);
            throw e;
        }
    }
}
```

---

### 任务 7：写入触发点改造

#### 7.1 RedisChatMemory.add() — 消息落库触发

**文件**：`modules/ai/memory/RedisChatMemory.java`

**改造思路**：在 `add()` 方法中，每条消息写入 Redis 后，同步发一条 MQ 消息。注入 `AiMessageArchivePublisher`。

```
改造前（伪码）：
  for (Message message : messages) {
      serialize → RPUSH
  }
  LTRIM → EXPIRE

改造后（伪码）：
  for (Message message : messages) {
      serialize → RPUSH
      // ---- 新增：异步落库 ----
      try {
          String[] parts = conversationId.split(":", 2);
          if (parts.length == 2) {
              Long userId = Long.valueOf(parts[0]);
              String sessionId = parts[1];
              AiMessagePersistDTO dto = AiMessagePersistDTO.builder()
                  .userId(userId)
                  .sessionId(sessionId)
                  .messageUid(UUID.randomUUID().toString())
                  .role(message.getMessageType().name())
                  .contentType("text")
                  .content(message.getText())
                  .build();
              aiMessageArchivePublisher.publish(dto);
          }
      } catch (Exception e) {
          log.warn("发送AI消息落库MQ失败(不影响对话)", e);
      }
      // ---- 新增结束 ----
  }
  LTRIM → EXPIRE
```

**注意事项**：
- `conversationId` 格式为 `userId:sessionId`（由 Controller 拼接），需要 split 拆分
- MQ 发送失败只 warn 不抛异常，**不能阻断对话主链路**
- `messageUid` 使用 `UUID.randomUUID().toString()`，保证幂等键全局唯一
- 一期 `tokensUsed`/`modelName`/`requestId`/`finishReason` 传 null，二期可从 ChatResponse metadata 中提取

#### 7.2 AiSessionServiceImpl.touchSession() — 会话落库触发

**文件**：`modules/ai/service/impl/AiSessionServiceImpl.java`

**改造思路**：在 `touchSession()` 方法末尾，Redis 写完后发一条 `AI_SESSION_UPSERT` MQ 消息。注入 `AiSessionArchivePublisher`。

```
改造前（伪码）：
  // ... 更新 Redis Hash 各字段 ...
  opsForZSet().add(indexKey, sessionId, now);
  expire(indexKey, SESSION_TTL);

改造后（伪码）：
  // ... 更新 Redis Hash 各字段 ...（不变）
  opsForZSet().add(indexKey, sessionId, now);
  expire(indexKey, SESSION_TTL);
  // ---- 新增：异步落库 ----
  try {
      AiSessionUpsertDTO dto = AiSessionUpsertDTO.builder()
          .userId(userId)
          .sessionId(sessionId)
          .title(title)
          .lastPreview(shorten(answer, 120))
          .msgCount(msgCount.intValue())
          .lastActiveAt(LocalDateTime.now())
          .deleted(false)
          .build();
      aiSessionArchivePublisher.publish(dto);
  } catch (Exception e) {
      log.warn("发送AI会话落库MQ失败(不影响对话)", e);
  }
  // ---- 新增结束 ----
```

#### 7.3 AiSessionServiceImpl.deleteSession() — 软删同步到 DB

**文件**：同上

在 `deleteSession()` 末尾追加 MQ 发送：

```java
try {
    AiSessionUpsertDTO dto = AiSessionUpsertDTO.builder()
        .userId(userId)
        .sessionId(sessionId)
        .deleted(true)
        .lastActiveAt(LocalDateTime.now())
        .build();
    aiSessionArchivePublisher.publish(dto);
} catch (Exception e) {
    log.warn("发送AI会话删除MQ失败", e);
}
```

#### 7.4 AiSessionServiceImpl.updateTitle() — 标题同步到 DB

**文件**：同上

在 `updateTitle()` 末尾追加 MQ 发送（只传 title 变更）：

```java
try {
    AiSessionUpsertDTO dto = AiSessionUpsertDTO.builder()
        .userId(userId)
        .sessionId(sessionId)
        .title(title)
        .lastActiveAt(LocalDateTime.now())
        .deleted(false)
        .build();
    aiSessionArchivePublisher.publish(dto);
} catch (Exception e) {
    log.warn("发送AI会话标题更新MQ失败", e);
}
```

---

### 任务 8：Cache-Aside 读路径改造（MySQL 回填）

> 此任务建议在任务 1-7 全部完成并验证双写正常后再实施。

#### 8.1 pageMessages() — 消息分页回填

**文件**：`AiSessionServiceImpl.java` 的 `pageMessages()` 方法

**改造逻辑**：

```
当前逻辑：
  Redis List 为空 → 返回空列表

改造后：
  Redis List 为空 → 查 MySQL（按 user_id + session_id + is_deleted=0，ORDER BY id ASC，分页）
                  → 如果 MySQL 有数据：
                      1. 返回当前页数据
                      2. 异步回填最近 50 条到 Redis List（可选，用于加速后续 ChatMemory.get()）
                  → MySQL 也为空 → 返回空列表
```

**MySQL 查询伪码**：

```java
// 注入 AiMessageMapper
LambdaQueryWrapper<AiMessage> wrapper = new LambdaQueryWrapper<AiMessage>()
    .eq(AiMessage::getUserId, userId)
    .eq(AiMessage::getSessionId, sessionId)
    .orderByAsc(AiMessage::getId);
// 使用 MyBatis-Plus 分页
Page<AiMessage> page = aiMessageMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
```

**回填 Redis 策略**：
- 只回填最近 50 条（与 `MAX_LIST_SIZE` 一致）
- 回填时设置与 `RedisChatMemory` 相同的 TTL（7 天）
- 回填格式必须与 `RedisChatMemory.add()` 写入的 JSON 格式一致：`{"type":"USER","content":"..."}`
- 回填操作用 `@Async` 异步执行，不阻塞当前请求

#### 8.2 listSessions() — 会话列表回填

**文件**：`AiSessionServiceImpl.java` 的 `listSessions()` 方法

**改造逻辑**：

```
当前逻辑：
  Redis ZSet 为空 → tryBackfillSessionIndexFromMemory()（从 memory key 回填）
                  → 仍为空 → 返回空列表

改造后：
  Redis ZSet 为空 → tryBackfillSessionIndexFromMemory()（保留，兼容未落库的旧数据）
                  → 仍为空 → 查 MySQL ai_conversation 表
                           → 有数据：回填 Redis（Hash + ZSet）→ 返回
                           → 无数据 → 返回空列表
```

**MySQL 查询伪码**：

```java
// 注入 AiConversationMapper
LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<AiConversation>()
    .eq(AiConversation::getUserId, userId)
    .orderByDesc(AiConversation::getLastActiveAt);
// 分页取当前页
Page<AiConversation> page = aiConversationMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
```

**回填 Redis 策略**：
- 将查到的会话写入 Redis Hash（session meta）和 ZSet（session index）
- 设置与当前 `SESSION_TTL`（30 天）一致的过期时间
- 回填后续请求直接走 Redis

---

### 任务 9：数据迁移策略

#### 9.1 存量 Redis 数据补迁移

对于部署落库功能时 Redis 中尚未过期的历史数据，需要一次性补迁移到 MySQL。

**方案**：编写一个一次性迁移任务（XXL-Job 或手动触发的 Controller 接口）：

```
1. SCAN 所有 rent:ai:chat:memory:* 的 key
2. 对每个 key：
   a. 解析出 userId 和 sessionId
   b. LRANGE 0 -1 取全部消息
   c. 逐条生成 messageUid（可用 "migrate_" + MD5(userId+sessionId+index) 保证幂等）
   d. 批量 INSERT ai_message（ON DUPLICATE KEY 忽略）
3. SCAN 所有 rent:ai:chat:session:* 的 key
4. 对每个 key：
   a. HGETALL 取元信息
   b. UPSERT ai_conversation
```

**注意**：
- 已过期的 Redis 数据无法恢复，这是预期行为
- 迁移脚本建议放在 `modules/ai/task/AiDataMigrationTask.java`
- 迁移完成后可删除该类，属于一次性代码

#### 9.2 灰度上线顺序

```
阶段 1：建表 + Consumer 部署（不发 MQ，Consumer 空跑）
阶段 2：开启双写（Redis + MQ → DB），观察消费延迟、重复率
阶段 3：执行存量迁移脚本
阶段 4：开启读路径 MySQL fallback（Cache-Aside）
阶段 5：全量验证，确认 Redis 过期后数据可从 MySQL 恢复
```

---

### 任务 10：测试清单

| # | 测试场景 | 验证方法 | 预期结果 |
|---|---------|---------|---------|
| 1 | 正常对话落库 | 发一条同步对话，查 ai_message 表 | 出现 2 条记录（USER + ASSISTANT） |
| 2 | 流式对话落库 | 发一条流式对话，查 ai_message 表 | 同上 |
| 3 | 会话元信息落库 | 对话后查 ai_conversation 表 | 出现 1 条，title/lastPreview/msgCount 正确 |
| 4 | 幂等验证 | 手动重发同一条 MQ 消息 | 不报错，不产生重复记录 |
| 5 | MQ 发送失败不阻断 | 停掉 RabbitMQ，发起对话 | 对话正常返回，日志 warn |
| 6 | 软删同步 | 删除会话后查 ai_conversation | is_deleted=1 |
| 7 | 标题更新同步 | 修改标题后查 ai_conversation | title 已更新 |
| 8 | Redis 过期后消息回填 | 手动删除 memory key，调用 pageMessages | 从 MySQL 返回数据 |
| 9 | Redis 过期后会话列表回填 | 手动删除 session index，调用 listSessions | 从 MySQL 返回数据 |
| 10 | 存量迁移 | 执行迁移脚本，对比 Redis 与 MySQL 数据 | 数据一致 |

---

## 四、文件清单总览

| 操作 | 文件路径 | 说明 |
|------|---------|------|
| 新建 | `deploy/sql/upgrade/20260226_ai_chat_archive.sql` | DDL 脚本 |
| 修改 | `common/constant/MqConstants.java` | 新增 AI 落库常量 |
| 新建 | `modules/ai/dto/AiMessagePersistDTO.java` | 消息落库 MQ 消息体 |
| 新建 | `modules/ai/dto/AiSessionUpsertDTO.java` | 会话落库 MQ 消息体 |
| 新建 | `modules/ai/publisher/AiMessageArchivePublisher.java` | 消息落库生产者 |
| 新建 | `modules/ai/publisher/AiSessionArchivePublisher.java` | 会话落库生产者 |
| 新建 | `modules/ai/entity/AiConversation.java` | 会话实体 |
| 新建 | `modules/ai/entity/AiMessage.java` | 消息实体 |
| 新建 | `modules/ai/mapper/AiConversationMapper.java` | 会话 Mapper |
| 新建 | `modules/ai/mapper/AiMessageMapper.java` | 消息 Mapper |
| 新建 | `resources/mapper/ai/AiConversationMapper.xml` | 会话 Mapper XML |
| 新建 | `resources/mapper/ai/AiMessageMapper.xml` | 消息 Mapper XML |
| 新建 | `modules/ai/listener/AiMessageArchiveConsumer.java` | 消息落库消费者 |
| 新建 | `modules/ai/listener/AiSessionArchiveConsumer.java` | 会话落库消费者 |
| 修改 | `modules/ai/memory/RedisChatMemory.java` | add() 中新增 MQ 发送 |
| 修改 | `modules/ai/service/impl/AiSessionServiceImpl.java` | touchSession/deleteSession/updateTitle 中新增 MQ 发送；pageMessages/listSessions 增加 MySQL fallback |
| 新建 | `modules/ai/task/AiDataMigrationTask.java`（可选） | 存量数据迁移脚本 |

---

## 五、实施建议

1. **按任务编号顺序实施**：1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9
2. **任务 1-7 是最小闭环**：完成后即可实现"对话自动落库"
3. **任务 8 是读路径增强**：建议双写稳定后再做
4. **任务 9 是一次性迁移**：视存量数据量决定是否需要
5. **MQ 发送失败绝不阻断对话**：所有 publisher 调用都要 try-catch，只 warn 不抛
6. **Consumer 幂等是底线**：DuplicateKeyException 必须捕获并 ack
