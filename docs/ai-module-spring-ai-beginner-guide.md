# AI 模块实现说明（Spring AI 初学者版）

> 适用项目：`rentHouse-admin-h5-backend`  
> 目标读者：刚接触 Spring AI，希望快速理解“当前项目里 AI 是怎么跑起来的”。

---

## 1. 先看结论：你这个项目的 AI 架构是什么？

当前 AI 模块是一个典型的 **“ChatClient + Advisor + Tool Calling + Redis Memory + MQ 异步归档”** 架构：

1. 前端调 `/ai/chat` 或 `/ai/stream(/v2)`。
2. Controller 提取 `userId` + `role`，组装隔离会话 ID（`userId:sessionId`）。
3. Service 用 `ChatClient` 发起请求，并按角色动态注入：
   - System Prompt（角色人设）
   - ChatMemory（Redis）
   - Tool（Tool Calling）
4. 模型返回答案后：
   - 通过 Spring AI 的 `MessageChatMemoryAdvisor` 自动写入 Redis 会话记忆；
   - 业务层更新会话元信息（标题、预览、活跃时间）；
   - 通过 RabbitMQ 异步落库到 `ai_message` / `ai_conversation`。

这个实现已经具备生产常见能力：**会话上下文、工具调用、流式输出、历史记录、冷热分层存储**。

---

## 2. 代码结构与职责（按阅读优先级）

### 2.1 入口层

- `modules/ai/controller/AiChatController.java`
  - `POST /ai/chat`：同步回答
  - `POST /ai/stream`：SSE 文本流
  - `POST /ai/stream/v2`：SSE 结构化事件流（支持卡片）

- `modules/ai/controller/AiSessionController.java`
  - 会话创建、列表、历史消息分页、改标题、软删除

### 2.2 核心编排层

- `modules/ai/service/impl/AiChatServiceImpl.java`
  - 聊天主流程（system prompt + advisors + tools + call/stream）
  - v2 事件协议拼装（`message.start` / `part.delta` / `done`）

- `modules/ai/service/impl/AiSessionServiceImpl.java`
  - 会话元信息维护（Redis Hash + ZSet）
  - 历史消息分页、会话列表分页、兼容性回填

### 2.3 Spring AI 配置层

- `modules/ai/config/AiConfig.java`
  - `ChatClient` Bean
  - 默认 Advisor 链：日志、记忆、安全词防护

- `modules/ai/prompt/AiSystemPrompts.java`
  - 根据 `UserRoleEnum` 切换不同角色 prompt（租客/房东/管理员）

### 2.4 工具调用层（Tool Calling）

- `modules/ai/tools/AiToolProvider.java`
  - 按角色构造 `ToolCallback` 列表
  - 当前已实现：
    - `searchHouses`
    - `getHouseDetail`
    - `listMyAppointments`
    - `listMyBills`
    - `getIncomeOverview`
    - `getPlatformIncomeOverview`
    - `getPlatformIncomeOverviewByAnnotation`（`@Tool` 示例）
  - 当前未实现（TODO）：合同、报修、更多管理员分析类工具

### 2.5 记忆与归档层

- `modules/ai/memory/RedisChatMemory.java`
  - 实现 `ChatMemory`（Redis List）
  - 支持 TTL、最大长度裁剪、元数据（`METADATA`）

- `modules/ai/publisher/*` + `modules/ai/listener/*`
  - RabbitMQ 生产/消费，异步落库

- `modules/ai/entity/*`
  - `ai_conversation` / `ai_message` 实体

---

## 3. 依赖与配置（Spring AI 是怎么接进来的）

## 3.1 Maven 依赖

在 `backend/pom.xml` 中，你项目使用：

- Spring Boot `3.4.0`
- Spring AI BOM `1.1.2`
- `spring-ai-starter-model-openai`
- 自定义 `RedisChatMemory`（通过 `MessageChatMemoryAdvisor` 接入）

## 3.2 模型配置（兼容 OpenAI 协议）

在 `application-dev.yml` / `application-docker.yml`：

```yml
spring:
  ai:
    openai:
      base-url: https://api.siliconflow.cn
      api-key: ${SILICONFLOW_API_KEY:...}
      chat:
        options:
          model: deepseek-ai/DeepSeek-V3.2
```

说明：

1. 你们走的是 `spring.ai.openai` 适配层；
2. 但实际供应商是 SiliconFlow（兼容 OpenAI API），模型是 DeepSeek；
3. 这也是 Spring AI 常见实践：**统一 OpenAI 接口，底层可替换不同兼容服务商**。

---

## 4. 一次对话完整链路（最重要）

以下以 `POST /ai/chat` 为例：

1. 前端传入：`question` + `sessionId`。
2. `AiChatController` 取登录用户：
   - `userId = StpUtil.getLoginIdAsLong()`
   - `role = UserContext.getRole()`
   - 组装 `isolatedSessionId = userId + ":" + sessionId`
3. 进入 `AiChatServiceImpl.chat(...)`：
   - `AiSystemPrompts.forRole(role)` 取 system prompt
   - `AiToolProvider.getTools(role, userId)` 取可用工具
   - `chatClient.prompt()...user(question)` 构建请求
   - Advisor 参数中注入 conversationId（用于 memory）
   - 有工具就 `promptSpec.toolCallbacks(...)`
4. `promptSpec.call().content()` 获取回答。
5. `touchSessionMeta(...)` 更新会话元信息。
6. Memory 与归档：
   - `MessageChatMemoryAdvisor` 会驱动 `RedisChatMemory.add()`写记忆；
   - `RedisChatMemory.add()` 内部会发布 `AI_MESSAGE_PERSIST` MQ；
   - `AiMessageArchiveConsumer` 消费后写 `ai_message` 表。

`/ai/stream` 和 `/ai/stream/v2` 逻辑一致，区别只在返回形式：

- `/ai/stream`：纯文本 chunk + `[END]`
- `/ai/stream/v2`：结构化 JSON 事件流，能承载 `house_card` 等结构化内容

---

## 5. ChatClient + Advisor：本项目里怎么落地的

`AiConfig.chatClient()` 设置了默认 Advisor 链：

1. `SimpleLoggerAdvisor`：请求/响应日志；
2. `MessageChatMemoryAdvisor`：接管记忆读写；
3. `SafeGuardAdvisor`：敏感词拦截（当前词库还是占位词，建议尽快改成真实词库）。

关键设计点：

1. **System Prompt 没有写在配置层**，而是在 Service 按角色动态传入；
2. 会话隔离通过 `ChatMemory.CONVERSATION_ID = userId:sessionId` 保证；
3. Service 层完全不依赖 `StpUtil`，避免 Reactor/SSE 异步线程拿不到登录上下文。

---

## 6. Tool Calling：你的项目是怎么做函数调用的

你当前是**混合模式**：

1. 主链路使用 `FunctionToolCallback`（按角色 + userId 动态组装）；
2. 新增了一个 `@Tool` 注解示例（管理员工具 `getPlatformIncomeOverviewByAnnotation`）。

其中，`FunctionToolCallback` 适合你这种“每次请求动态拼工具”的场景，`@Tool` 更适合固定工具 Bean。

1. `AiToolProvider` 根据角色决定可用工具集合；
2. Tool 入参是 record（如 `HouseSearchRequest`）并带字段描述；
3. Tool 内部直接调用现有业务服务 `HouseService`；
4. 返回值是精简 DTO（减 token）或用户友好错误文案；
5. v2 流式时会额外把工具结果收集成 `houseCards`，作为结构化 part 输出给前端；
6. 管理员场景演示了 `promptSpec.tools(adminAnnotatedTools)` 注入注解工具对象。

角色工具现状：

- `TENANT`：搜索房源 + 房源详情 + 我的预约 + 我的账单
- `LANDLORD`：搜索房源 + 房源详情 + 收入概览 + 我的预约 + 我的账单
- `ADMIN`：平台收入概览（含 `@Tool` 注解示例）

---

## 7. 会话记忆与历史：Redis 里到底存了什么

## 7.1 Key 设计

- 记忆 List：`rent:ai:chat:memory:{userId}:{sessionId}`
- 会话元信息 Hash：`rent:ai:chat:session:{userId}:{sessionId}`
- 会话索引 ZSet：`rent:ai:chat:sessions:{userId}`

## 7.2 记忆策略

- `RedisChatMemory` 最大保存 `50` 条（`LTRIM`），防止 BigKey 和 token 膨胀；
- TTL `7` 天（活跃会话每次交互刷新）；
- 支持 `METADATA` 类型（例如 `house_cards`），不会注入模型上下文，只用于历史还原。

## 7.3 会话元信息策略

- `AiSessionServiceImpl.touchSession()` 每轮对话后刷新：
  - `lastActiveAt`
  - `lastPreview`
  - `msgCount`
  - ZSet 排序
- 会话 TTL `30` 天；
- 索引缺失时支持从 memory key 自动回填（兼容旧数据）。

---

## 8. 异步落库：为什么是 Redis + MQ + MySQL 三层

你们现在不是“只放 Redis”，而是：

1. **Redis** 存热数据（低延迟、便于上下文拼接）
2. **RabbitMQ** 解耦主链路与持久化
3. **MySQL** 存长期归档（审计/统计/回溯）

消息链路：

1. `RedisChatMemory.add()` -> `AiMessageArchivePublisher.publish()`
2. `AiMessageArchiveConsumer` -> `ai_message`
3. `AiSessionServiceImpl.touchSession/updateTitle/deleteSession()` -> `AiSessionArchivePublisher.publish()`
4. `AiSessionArchiveConsumer` -> upsert `ai_conversation`

建表脚本位置：`deploy/sql/upgrade/20260226_ai_chat_archive.sql`。

---

## 9. 接口总览（给前后端联调）

聊天接口：

1. `POST /ai/chat`
2. `POST /ai/stream`
3. `POST /ai/stream/v2`

会话接口：

1. `POST /ai/session/create`
2. `GET /ai/session/list`
3. `GET /ai/session/messages`
4. `PATCH /ai/session/title`
5. `DELETE /ai/session/{sessionId}`

请求体（聊天）：

```json
{
  "question": "我想在浦东租两居，预算5000以内",
  "sessionId": "ai_1740999999999_1234"
}
```

---

## 10. 初学者建议的阅读顺序（30 分钟上手）

1. `AiChatController`：先看接口输入输出。
2. `AiChatServiceImpl`：看 prompt + advisors + tools + call/stream 主流程。
3. `AiConfig`：理解 Spring AI Bean 如何组装。
4. `AiToolProvider`：理解函数调用如何接业务服务。
5. `RedisChatMemory`：理解上下文持久化策略。
6. `AiSessionServiceImpl`：理解会话列表/历史消息机制。
7. `publisher/listener`：理解异步归档解耦。

---

## 11. 当前实现的边界与改进建议

### 11.1 已实现

1. 角色化 prompt
2. Tool Calling（房源搜索/详情、预约列表、账单列表、收入概览）
3. 同步 + SSE 流式 + v2 结构化流
4. Redis 会话记忆 + 元信息管理
5. RabbitMQ 异步落库

### 11.2 暂未实现/待完善

1. 管理员工具集仍较少（当前仅平台收入概览）
2. 更多租客/房东业务工具（合同、报修）
3. 敏感词词库（当前是示例词）
4. 自动化测试（AI 模块几乎无专门测试）
5. 真正的 RAG（当前没有向量检索链路）

---

## 12. 如果你要继续扩展，建议从这 2 件事开始

1. 新增一个业务 Tool（例如“查询我的合同”）  
   这是最能理解 Spring AI Tool Calling 的练习，且与现有架构完全兼容。

2. 给 `AiChatServiceImpl` 增加可观测字段  
   例如在日志/落库中补 `modelName`、`tokensUsed`、`requestId`，后续做成本统计会很实用。

---

## 13. 关键文件清单（快速定位）

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiSessionController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiSessionServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/memory/RedisChatMemory.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/AiSystemPrompts.java`
- `backend/src/main/resources/application-dev.yml`
- `deploy/sql/upgrade/20260226_ai_chat_archive.sql`

---

## 14. 新增 Tool 实战记录：`listMyBills`（本次）

这部分记录你后续继续加 Tool 时可以直接复用的做法。

### 14.1 目标

实现一个**只读**工具 `listMyBills`，让 AI 能查询当前用户账单，支持：

1. 角色隔离：租客查“我的应付账单”，房东查“我的应收账单”；
2. 条件筛选：`status`、`agreementId`、`houseId`；
3. 分页：`pageNo`、`pageSize`（默认 5，最大 10）。

### 14.2 为什么要先改 Service

`RentBillService` 原有查询方法依赖 `UserContext.getRequiredUserId()`。  
AI Tool 调用链不应该依赖 ThreadLocal，所以先补了显式 userId 方法：

1. `queryBillPageByUserId(...)`
2. `queryLandlordBillPageByUserId(...)`

然后原方法改为委托到新方法，避免影响控制器现有行为。

### 14.3 新增的 Request / Result

1. `BillListRequest`
   - `status`: 0-待支付 1-已支付 2-已逾期 3-已作废 4-已退还
   - `agreementId`
   - `houseId`
   - `pageNo`
   - `pageSize`
2. `BillListResult`
   - 分页元信息：`pageNo` / `pageSize` / `total` / `hasMore`
   - `BillItem`：`billNo`、`houseTitle`、`billMonth`、`totalAmount`、`dueDate`、`status`、`statusName` 等

### 14.4 AiToolProvider 接入点

`listMyBills` 通过 `FunctionToolCallback.builder("listMyBills", ...)` 构建，  
并在两个角色工具集中接入：

1. `TENANT` 工具集
2. `LANDLORD` 工具集

执行时按角色分流调用：

1. 租客：`rentBillService.queryBillPageByUserId(...)`
2. 房东：`rentBillService.queryLandlordBillPageByUserId(...)`

### 14.5 返回策略（为什么这样设计）

1. 返回精简字段，减少模型 token 压力；
2. 统一输出 `status` + `statusName`，方便模型直接解释；
3. 失败时返回友好文本，不把异常栈暴露给模型。

### 14.6 你后续新增 Tool 的复用模板

1. 先确认业务 Service 是否依赖 `UserContext`；
2. 如依赖，先补 `xxxByUserId(...)` 显式方法；
3. 定义 `request/result` record；
4. 在 `AiToolProvider` 新增 `FunctionToolCallback` 方法；
5. 按角色接入到 `buildTenantTools/buildLandlordTools/buildAdminTools`；
6. 更新本说明文档对应章节（实现状态 + 实战记录）。
