# Spring AI 模块答辩说明

> 适用范围：当前项目 `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai`  
> 目标：让你能单独讲清楚“项目里的 Spring AI 是怎么落地的”

## 1. 一句话介绍

本项目里的 AI 模块不是一个简单的“调用大模型接口”，而是一个面向租房业务的智能助手模块。  
它基于 `Spring AI` 统一封装模型调用，并组合了 `Prompt 工程`、`Tool Calling`、`Redis 上下文记忆`、`SSE 流式返回`、`RabbitMQ 异步归档` 和 `会话管理`，让 AI 能服务真实业务场景。

---

## 2. 先说结论：当前模块架构是什么

可以把它概括成下面这条链路：

```text
前端 H5
  -> POST /ai/stream/v2
  -> AiChatController
  -> AiChatServiceImpl
  -> ChatClient（Spring AI）
  -> PromptAssembler + MessageChatMemoryAdvisor + ToolCallbacks
  -> SiliconFlow(OpenAI兼容) / DeepSeek-V3.2
  -> SseEventSender 流式返回 text/card/done
  -> Redis 保存热会话
  -> RabbitMQ 异步归档
  -> MySQL 保存冷数据
```

这个架构的核心目标有 4 个：

- 让 AI 能持续对话，而不是单轮问答。
- 让 AI 能调用真实业务工具，而不是胡编答案。
- 让前端看到流式输出和结构化卡片。
- 让会话既有低延迟热数据，也有可追溯历史归档。

---

## 3. 依赖和配置是怎么接进来的

### 3.1 Maven 依赖

后端在 `backend/pom.xml` 中引入了：

- `spring-ai-bom`，版本 `1.1.2`
- `spring-ai-starter-model-openai`

这里说明一点：

- 项目用的是 Spring AI 的统一抽象层。
- 但底层不是 OpenAI 官方平台，而是接入了兼容 OpenAI 协议的 SiliconFlow。

### 3.2 模型配置

配置位置：

- `backend/src/main/resources/application-docker.yml`
- `backend/src/main/resources/application-dev.yml`

当前关键配置可以概括为：

```yml
spring:
  ai:
    model:
      chat: openai
    openai:
      base-url: https://api.siliconflow.cn
      api-key: ${SILICONFLOW_API_KEY}
      chat:
        options:
          model: deepseek-ai/DeepSeek-V3.2
```

这说明：

- Spring AI 这里走的是 OpenAI 兼容协议适配层。
- 真实模型提供商是 SiliconFlow。
- 当前默认模型是 `DeepSeek-V3.2`。

如果老师问“为什么这样做”，可以答：

- 因为 Spring AI 提供统一接口，底层模型供应商可以替换，后续迁移成本更低。

---

## 4. 代码结构怎么分层

### 4.1 Controller 层

核心入口：

- `AiChatController`
- `AiSessionController`

职责：

- 接收前端请求
- 取当前登录用户 ID 和角色
- 组装隔离会话 ID
- 调用 Service 层

这里最关键的一点是：

- 会话 ID 不是直接用前端传进来的 `sessionId`
- 而是拼成 `userId:sessionId`

这样做是为了避免不同用户使用同名 sessionId 时发生串话。

### 4.2 Service 层

核心类：

- `AiChatServiceImpl`
- `AiSessionServiceImpl`

职责：

- 对话主流程编排
- Prompt 组装
- Tool Calling 注入
- SSE 流式响应
- 会话元信息维护
- 历史消息分页

### 4.3 配置层

核心类：

- `AiConfig`

职责：

- 创建 `ChatClient`
- 注册 `MessageChatMemoryAdvisor`
- 注册日志和安全 Advisor
- 创建 AI 流式任务执行器

### 4.4 Memory 层

核心类：

- `RedisChatMemory`

职责：

- 实现 Spring AI 的 `ChatMemory`
- 把对话消息保存到 Redis List
- 裁剪上下文窗口
- 刷新 TTL
- 异步发送 MQ 做历史归档

### 4.5 Tool 层

核心类：

- `AiToolProvider`

职责：

- 按角色动态返回 `ToolCallback`
- 把自然语言请求和业务服务连接起来

### 4.6 Prompt 层

核心类：

- `PromptAssembler`
- `PromptTemplateLoader`
- `ToolCapabilityFormatter`

职责：

- 组合基础 Prompt、角色 Prompt、运行时能力描述和工具策略

---

## 5. 一次 AI 请求完整是怎么跑的

下面以 `POST /ai/stream/v2` 为例：

### 第一步：前端发起流式请求

前端把 `question` 和 `sessionId` 传给后端。

### 第二步：Controller 做用户隔离

`AiChatController` 会：

- 通过 `StpUtil.getLoginIdAsLong()` 获取当前用户
- 通过 `UserContext.getRole()` 获取当前角色
- 把会话号拼成 `userId:sessionId`

这样 Redis 里的上下文和会话元数据都是用户隔离的。

### 第三步：Service 动态组装 AI 请求

`AiChatServiceImpl` 会做几件事：

1. 调用 `PromptAssembler.build(role, userId, now)` 生成 System Prompt
2. 调用 `AiToolProvider.getTools(role, userId, sender)` 获取当前角色可用工具
3. 通过 `chatClient.prompt()` 构造请求
4. 注入 `ChatMemory.CONVERSATION_ID`
5. 调用 `stream().content()` 获取模型流式输出

### 第四步：通过 SSE 实时推送

`SseEventSender` 会把流式结果包装成统一事件，返回给前端。

当前 v2 协议里常见的类型有：

- `text`
- `card`
- `error`
- `done`

所以它不仅能返回纯文本，还能交错返回房源卡片。

### 第五步：更新会话元信息

流式结束后，`AiChatServiceImpl` 会异步回写：

- 会话标题
- 最后一条预览
- 活跃时间
- 消息数

这些由 `AiSessionServiceImpl.touchSession()` 完成。

### 第六步：热数据和冷数据分层保存

- 热数据先写 Redis，保证上下文读取快。
- 同时通过 MQ 异步归档到 MySQL，保证历史消息可追溯。

---

## 6. Spring AI 在这个项目里具体用了哪些能力

### 6.1 `ChatClient`

`ChatClient` 是当前模块的调用核心。

它的价值是：

- 屏蔽底层模型调用细节
- 统一拼接 Prompt、Advisor、Memory、Tool Calling
- 同步和流式两种调用路径都能统一处理

在本项目里：

- 同步接口走 `promptSpec.call().content()`
- 流式接口走 `promptSpec.stream().content()`

### 6.2 `MessageChatMemoryAdvisor`

这个 Advisor 负责把 ChatMemory 接进调用链。

在本项目里：

- 它并不是直接用默认内存实现
- 而是接入自定义的 `RedisChatMemory`

这样每次调用时都能：

- 读取已有上下文
- 追加最新消息
- 自动复用同一会话历史

### 6.3 `SafeGuardAdvisor`

它负责做基础敏感词拦截。

在答辩时你可以这样说：

- 这是对 AI 输出链路的一层保护，避免明显违规词直接进入模型处理流程。
- 当前词库还是基础版，后续可扩展成真实业务词库或审核策略。

### 6.4 Tool Calling

`AiToolProvider` 使用 `FunctionToolCallback` 注册工具。

这一步的本质是：

```text
大模型
  -> 决定是否调用工具
  -> Spring AI ToolCallback
  -> 业务 Service
  -> 返回真实业务数据
  -> 模型再组织自然语言回答
```

这就是为什么项目里的 AI 不是“纯聊天”，而是“能查询业务数据的智能助手”。

---

## 7. Prompt 工程是怎么做的

这个项目没有把 Prompt 写成一大段硬编码字符串，而是做了模块化拆分。

`PromptAssembler` 会拼接：

- 基础身份 Prompt
- 安全约束 Prompt
- 输出风格 Prompt
- 角色 Prompt
- 运行时能力说明
- 工具策略说明

这样做的好处：

- 便于维护
- 角色之间能差异化
- 提示词治理更清晰
- 新增工具时可以同步更新能力说明

如果老师问“为什么不能只写一句 system prompt”，你可以答：

- 因为业务 AI 需要长期维护，Prompt 也应该工程化，而不是一次性写死。

---

## 8. Memory 为什么自己实现 Redis 版本

`RedisChatMemory` 是这个模块很值得讲的点。

### 8.1 为什么不用内存存储

- 内存只适合单机临时调试。
- 项目里要支持多轮对话、历史消息和重启后恢复，所以更适合放 Redis。

### 8.2 Redis 里存了什么

主要是一个 List：

```text
rent:ai:chat:memory:{conversationId}
```

每条消息会保存：

- 消息类型
- 文本内容
- 时间戳
- 稳定消息 UID

### 8.3 为什么要裁剪窗口

项目里做了：

- 最大只保留最近 `50` 条
- TTL 默认 `7` 天

原因：

- 避免 Redis BigKey
- 避免上下文无限增长导致 token 爆炸
- 活跃会话自动续命，不活跃会话自动过期

### 8.4 为什么有 `METADATA`

除了文本消息，还会保存像房源卡片这样的结构化元数据。

但是：

- 这些元数据不会注入模型上下文
- 只用于前端历史回放

所以 `get()` 时会跳过 `METADATA`，避免污染模型上下文。

---

## 9. Tool Calling 在当前项目里怎么落地

`AiToolProvider` 会按角色动态提供工具。

### 租客可用

- `searchHouses`
- `getHouseDetail`
- `listMyAppointments`

### 房东可用

- `searchHouses`
- `getHouseDetail`
- `getIncomeOverview`
- `listMyAppointments`

### 管理员可用

- `getPlatformIncomeOverview`

这说明系统不是“所有人共用同一工具集”，而是做了角色边界控制。

### 为什么这样设计

- 防止权限越界
- 减少模型可见能力，降低误调用概率
- 让 Prompt 中的能力描述和真实工具集合保持一致

### 一个典型例子

比如用户说：

> 我想在西湖区找一套预算 3000 到 5000 的一居室

模型可能会调用 `searchHouses`：

- 自然语言先经过参数归一化
- 再调用 `houseService.pageForUserCursor(dto)`
- 最终返回结构化房源结果

如果是流式场景，还会同步把房源卡片发给前端。

---

## 10. SSE 流式返回为什么这样设计

### 10.1 为什么 AI 用 SSE 而不是 WebSocket

- AI 对话主要是服务端持续向前端输出内容，本质是单向流。
- SSE 基于 HTTP，接入成本低，适合文本流式输出。
- WebSocket 更适合双向实时通信，比如聊天模块。

### 10.2 当前实现有什么细节

`AiChatServiceImpl.chatStreamV2()` 的关键点：

- 创建 `SseEmitter`
- 生成 `messageId`
- 用 `aiTaskExecutor` 在虚拟线程里消费上游流
- 每拿到一个 chunk，就用 `SseEventSender.text()` 发送
- 工具结果可以通过 `sender.card()` 发送结构化卡片
- 正常结束时发送 `done`
- 异常时发送 `error`

### 10.3 为什么要封装 `SseEventSender`

因为直接在多个地方 `emitter.send()` 容易出现问题：

- 并发发送不安全
- 客户端断连后异常不好统一处理
- 终态后还发送事件会出错
- 卡片历史不好集中保存

所以这里抽象了一层发送器，统一处理：

- JSON 序列化
- 线程安全发送
- 断连短路
- 终态关闭
- 已发送卡片缓存

---

## 11. 会话管理为什么单独做一层

AI 模块不只是“能聊天”，还要有“产品化会话能力”。

`AiSessionServiceImpl` 主要负责：

- 创建会话
- 会话列表分页
- 历史消息分页
- 修改标题
- 软删除会话
- 维护会话元信息和排序索引

Redis 里不仅有聊天内容，还有：

- 会话 Hash 元信息
- 会话 ZSet 排序索引

这样做的好处：

- 前端能看到会话列表
- 可以按活跃时间排序
- 可以展示标题、最后预览、消息数

---

## 12. 为什么还要 RabbitMQ 异步归档

如果所有消息都同步写 MySQL，会拖慢 AI 主链路。

所以这里做了冷热分层：

- Redis 负责热数据
- RabbitMQ 负责解耦主链路和持久化
- MySQL 负责长期归档

`RedisChatMemory.add()` 在写完 Redis 后，会异步发布消息归档事件。  
会话标题、删除、活跃时间变化，也会异步发布会话归档事件。

这样做的优点：

- 主链路更快
- 历史数据更完整
- 对话体验和长期存储兼顾

---

## 13. 这个设计的亮点可以怎么讲

如果老师问“你这个 Spring AI 做得和普通调用大模型接口有什么区别”，可以从下面 5 点答：

### 亮点 1：角色化业务 AI，不是普通聊天机器人

- 不同角色拿到不同 Prompt 和不同工具。

### 亮点 2：Prompt 工程化

- Prompt 被拆成基础模板、角色模板和运行时模板，不是硬编码一大段字符串。

### 亮点 3：Tool Calling 接真实业务

- AI 查询的是房源、预约、收入这些真实数据，而不是编造。

### 亮点 4：SSE + 卡片协议

- 不只返回文本，还能边输出边返回结构化房源卡片。

### 亮点 5：Redis + MQ + MySQL 冷热分层

- 兼顾实时性、上下文能力和历史归档。

---

## 14. 老师可能会追问的 Spring AI 问题

### Q1：为什么选 Spring AI？

回答要点：

- 它把模型调用、记忆、工具、Prompt、流式输出统一抽象了出来。
- 我不需要自己手搓整套 LLM 接入框架。
- 后续切换模型供应商也更方便。

### Q2：为什么你这里是 `spring.ai.openai`，但实际用的是 DeepSeek？

回答要点：

- 因为 SiliconFlow 提供的是 OpenAI 兼容接口。
- Spring AI 这里调用的是 OpenAI 风格协议层，但底层模型可以是 DeepSeek。

### Q3：为什么要做 `userId:sessionId` 级别的会话隔离？

回答要点：

- 防止多用户 session 冲突和上下文串话。

### Q4：为什么工具调用不能直接暴露数据库？

回答要点：

- 那样权限边界很差，也不安全。
- 用 Tool Callback 可以把可访问能力限制在业务服务边界内。

### Q5：为什么 Redis 里只保留最近 50 条消息？

回答要点：

- 控制 token 成本
- 防止 BigKey
- 让上下文窗口保持稳定

### Q6：为什么 AI 流式返回用了虚拟线程？

回答要点：

- 因为流式响应本质上是一个长时间任务。
- 虚拟线程比平台线程更轻量，更适合这类大量阻塞等待场景。

---

## 15. 30 秒答法

如果老师让你 30 秒说清楚 Spring AI 模块，可以直接背下面这段：

> 我这个项目里的 AI 模块是基于 Spring AI 实现的，不是简单地调大模型接口，而是做成了面向租房业务的智能助手。后端通过 ChatClient 统一调用大模型，结合角色化 Prompt、Redis 会话记忆、Tool Calling、SSE 流式输出和 RabbitMQ 异步归档，让 AI 能查询真实房源、预约和收入数据，并把结果以文本和卡片形式实时返回前端。

---

## 16. 2 分钟答法

如果老师愿意多听一点，可以按这个顺序讲：

1. 我用 Spring AI 的 `ChatClient` 统一模型调用。
2. 底层接的是 SiliconFlow 的 OpenAI 兼容接口，模型是 DeepSeek-V3.2。
3. 请求进入后，我会先拿当前用户 ID 和角色，构造隔离会话 ID。
4. 然后通过 `PromptAssembler` 组装角色化 Prompt，再通过 `MessageChatMemoryAdvisor` 注入 Redis 上下文。
5. 如果用户的问题涉及业务查询，模型可以通过 Tool Calling 调用房源、预约、收入等工具。
6. 如果是流式接口，就通过 `SseEmitter` 和 `SseEventSender` 把文本和卡片实时推送给前端。
7. 最后会话热数据写 Redis，历史消息再通过 MQ 异步归档到 MySQL。

---

## 17. 建议你优先熟读的源码

如果你要重点看代码，建议按下面顺序：

1. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`
2. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`
3. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java`
4. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`
5. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/memory/RedisChatMemory.java`
6. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/PromptAssembler.java`
7. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiSessionServiceImpl.java`
8. `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSender.java`

---

## 18. 最后一句总结

你可以把整个模块总结成这句话：

> 这个项目里的 Spring AI 模块，本质上是“用 Spring AI 做统一编排，用 Redis 做上下文，用 Tool Calling 接业务，用 SSE 做流式体验，用 MQ 做异步归档”的一套业务型 AI 解决方案，而不是普通聊天接口。
