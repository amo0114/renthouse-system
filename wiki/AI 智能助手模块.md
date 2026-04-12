# AI 智能助手模块

## 模块概述

`ai` 模块基于 Spring AI 1.1.2 实现智能租房助手，支持 SSE 流式对话、多角色 Prompt 体系、Tool Calling（函数调用）和 Redis 聊天记忆。底层使用 SiliconFlow 平台托管的 DeepSeek V3.2 模型。

## 架构分层

```mermaid
graph TB
    subgraph H5 前端
        Composer[AiComposer<br/>输入组件]
        SSEClient[SSE Client<br/>fetch + ReadableStream]
        Store[useAiChatStore<br/>Pinia 状态管理]
        Renderers[Part 渲染器<br/>Markdown/HouseCard/Actions]
    end

    subgraph Backend API
        Controller[AiChatController<br/>/ai/stream/v2]
        ChatSvc[AiChatService]
        Prompt[PromptAssembler<br/>多角色 Prompt 组装]
        Tools[AiToolProvider<br/>函数工具注册]
        Memory[RedisChatMemory<br/>对话记忆]
    end

    subgraph 外部服务
        LLM[SiliconFlow<br/>DeepSeek V3.2]
    end

    subgraph 持久化
        Redis[(Redis<br/>热数据)]
        MQ[RabbitMQ<br/>异步归档]
        MySQL[(MySQL<br/>冷存储)]
    end

    Composer --> SSEClient
    SSEClient --> Controller
    Controller --> ChatSvc
    ChatSvc --> Prompt
    ChatSvc --> Tools
    ChatSvc --> Memory
    ChatSvc --> LLM
    Store --> SSEClient
    Store --> Renderers

    Memory --> Redis
    ChatSvc --> MQ --> MySQL
```

## API 接口

### 对话 (`/ai`)

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/ai/chat` | 同步对话 |
| POST | `/ai/stream` | SSE 流式对话 v1 |
| POST | `/ai/stream/v2` | SSE 流式对话 v2（推荐） |

### 会话管理 (`/ai/session`)

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/ai/session/create` | 创建会话 |
| GET | `/ai/session/list` | 会话列表（分页） |
| GET | `/ai/session/messages` | 会话消息列表 |
| PATCH | `/ai/session/title` | 修改会话标题 |
| DELETE | `/ai/session/{sessionId}` | 删除会话（软删除） |

## SSE v2 事件协议

流式响应使用结构化事件协议，支持多种内容类型的混合输出：

```
event: message.start
data: {"messageId":"xxx"}

event: part.start
data: {"partId":"p1","type":"markdown_text"}

event: part.delta
data: {"partId":"p1","delta":"你好，"}

event: part.delta
data: {"partId":"p1","delta":"有什么可以帮你的？"}

event: part.done
data: {"partId":"p1"}

event: message.done
data: {"messageId":"xxx"}

event: done
data: {}
```

### 支持的 Part 类型

| 类型 | 说明 | 前端渲染器 |
|------|------|------------|
| `markdown_text` | Markdown 文本 | MarkdownPart.vue |
| `house_card` | 房源卡片 | HouseCardPart.vue |
| `action_buttons` | 操作按钮 | ActionButtonsPart.vue |
| `citation_list` | 引用列表 | CitationListPart.vue |

## 多角色 Prompt 体系

系统使用模板化的 Prompt 组装机制，根据用户角色动态加载不同的系统提示词：

```
prompts/ai/
├── base/
│   ├── identity.md       # AI 身份定义
│   ├── guardrails.md     # 安全护栏
│   └── output-style.md   # 输出风格
├── roles/
│   ├── admin.md          # 管理员角色指令
│   ├── landlord.md       # 房东角色指令
│   └── tenant.md         # 租客角色指令
└── runtime/
    ├── capabilities.md   # 运行时能力描述
    └── tool-policy.md    # 工具使用策略
```

`PromptAssembler` 根据 `PromptContext`（用户角色、可用工具、会话上下文）组装最终的系统提示词。

## Tool Calling（函数调用）

`AiToolProvider` 根据用户角色动态注册可用工具：

| 工具 | 功能 | 可用角色 |
|------|------|----------|
| `searchHouses` | 搜索房源 | 租客、管理员 |
| `getHouseDetail` | 获取房源详情 | 租客、房东、管理员 |
| `listAppointments` | 查询预约列表 | 租客、房东 |
| `getIncomeOverview` | 收入概览 | 房东 |

## 存储架构

采用 **Redis 热 + MQ 异步 + MySQL 冷** 三层存储：

| 层 | 存储 | 数据 | TTL |
|---|------|------|-----|
| 热 | Redis List | 对话记忆（最近 N 轮） | 7 天 |
| 热 | Redis Hash | 会话元数据 | 30 天 |
| 热 | Redis ZSet | 会话索引（按最后活跃排序） | 30 天 |
| 冷 | MySQL | `ai_conversation` + `ai_message` | 永久 |

MQ 异步归档：消息通过 `AiMessageArchivePublisher` 发送到 RabbitMQ，`AiMessageArchiveConsumer` 消费后写入 MySQL。

## 前端 AI 模块架构

H5 前端的 AI 模块采用独立的分层架构（`src/modules/ai/`）：

| 层 | 目录 | 职责 |
|---|------|------|
| Domain | `domain/` | 纯类型定义 + 事件处理器（无框架依赖） |
| Infra | `infra/` | API 调用、SSE 客户端、Markdown 渲染管线 |
| Composables | `composables/` | 滚动控制、键盘适配等 Vue 组合式函数 |
| Store | `stores/` | Pinia 状态管理 + StreamContext 桥接 |
| Components | `components/` | UI 组件 + Part 类型渲染器 |

入口组件：`AiFab.vue`（浮动按钮 → 底部弹出聊天面板）

## 相关文档

- 项目文档：`docs/ai-module-spring-ai-beginner-guide.md` — Spring AI 入门指南
- 项目文档：`docs/ai-stream-v2.md` — SSE v2 协议设计
- 项目文档：`docs/ai-chat-archive-plan.md` — 聊天归档方案
- 项目文档：`docs/ai-session-redis.md` — Redis 会话存储设计
