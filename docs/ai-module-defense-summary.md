 # AI 模块答辩总结（项目当前实现版）

 > 适用场景：毕业答辩 / 项目汇报 / PPT 讲解  
 > 对应代码目录：`backend/src/main/java/com/snowvictor/renthousebackend/modules/ai`

 ## 1. 一句话定位

 本项目的 AI 模块不是一个简单的“大模型问答接口”，而是一个**面向租房平台业务的角色化智能助手系统**。  
 它把 **Spring AI、大模型对话、Redis 上下文记忆、SSE 流式输出、业务工具调用、会话管理、RabbitMQ 异步归档** 组合起来，让 AI 能够围绕“找房、看房、预约、经营数据查询”等真实业务场景提供服务。

 ---

 ## 2. 模块目标与业务价值

 ### 2.1 模块目标

 AI 模块主要解决 3 个问题：

 1. **让用户可以自然语言交互**：不需要记接口或功能入口，直接提问即可。
 2. **让 AI 能拿到真实业务数据**：通过工具调用查询房源、预约、收入等，而不是凭空生成。
 3. **让对话具备上下文与可追溯性**：通过 Redis 会话记忆 + MQ 异步落库，兼顾实时性和可归档性。

 ### 2.2 面向的角色

 当前 AI 模块按角色区分能力：

 - **租客**：找房、看房、查看自己的预约
 - **房东**：查询经营收入、查看预约，也可搜索房源
 - **管理员**：查看平台级收入概览

 这意味着它不是“一个统一的机器人”，而是一个**按身份动态切换能力边界的业务助手**。

 ---

 ## 3. 核心架构总览

 可以把当前 AI 模块概括成下面这条链路：

 ```text
 前端
   -> AI Controller
   -> AiChatServiceImpl / AiSessionServiceImpl
   -> Spring AI ChatClient
   -> PromptAssembler + AiToolProvider + ChatMemory
   -> Redis（上下文/会话热数据）
   -> RabbitMQ（异步归档）
   -> MySQL（长期存档）
 ```

 ### 3.1 API 层

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`

 作用：对外提供 AI 对话入口。

 主要接口：

 - `POST /ai/chat`：同步问答，返回完整文本
 - `POST /ai/stream/v2`：SSE 流式问答，支持文本与卡片交错返回

 关键点：

 - 通过 `StpUtil.getLoginIdAsLong()` 获取当前用户 ID
 - 通过 `UserContext.getRole()` 获取当前角色
 - 将前端会话号组装成 `userId:sessionId`，避免不同用户使用同一 sessionId 时发生串话

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiSessionController.java`

 作用：管理 AI 会话生命周期。

 主要接口：

 - `POST /ai/session/create`：创建会话
 - `GET /ai/session/list`：查询会话列表
 - `GET /ai/session/messages`：分页查询历史消息
 - `PATCH /ai/session/title`：修改标题
 - `DELETE /ai/session/{sessionId}`：软删除会话

 ---

 ## 4. 服务层设计

 ### 4.1 对话服务

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`

 它是 AI 模块的核心调度中心，主要职责有：

 1. 动态组装 System Prompt
 2. 按角色注入业务工具
 3. 调用 Spring AI `ChatClient`
 4. 绑定 `ChatMemory.CONVERSATION_ID`
 5. 处理同步聊天或 SSE 流式聊天
 6. 对话结束后回写会话元信息

 这里的设计非常重要：**AI 本身不直接访问数据库，也不直接决定业务数据，而是通过工具调用到业务服务层拿真实结果。**

 ### 4.2 会话服务

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiSessionServiceImpl.java`

 它负责 AI 会话在 Redis 中的会话元信息维护，主要包括：

 - 创建会话 ID
 - 维护会话 Hash 元数据
 - 维护按活跃时间排序的 ZSet 索引
 - 历史消息分页读取
 - 会话标题修改
 - 会话软删除
 - 兼容历史数据回填索引

 这个服务说明项目不是“只会聊”，而是已经具备了**会话产品化能力**。

 ---

 ## 5. Spring AI 接入方式

 ### 5.1 AI 配置

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java`

 这里完成了 Spring AI 的核心装配：

 - `ChatClient`
 - `MessageChatMemoryAdvisor`
 - `SimpleLoggerAdvisor`
 - `SafeGuardAdvisor`
 - `ChatMemory`（实际由 RedisChatMemory 提供）
 - `aiTaskExecutor`（虚拟线程执行器）

 `ChatClient` 默认挂载 3 类 Advisor：

 1. **日志 Advisor**：便于排查问题
 2. **记忆 Advisor**：自动接入聊天上下文
 3. **安全 Advisor**：拦截敏感词

 ### 5.2 模型配置

 配置文件：

 - `backend/src/main/resources/application.yml`
 - `backend/src/main/resources/application-dev.yml`

 当前实现采用：

 - `spring.ai.model.chat: openai`
 - OpenAI 兼容接入
 - `base-url: https://api.siliconflow.cn`
 - 模型：`deepseek-ai/DeepSeek-V3.2`

 也就是说，本项目在工程上采用的是：**Spring AI 统一抽象 + SiliconFlow 提供 OpenAI 兼容模型接入**。

 ---

 ## 6. Prompt 工程设计

 ### 6.1 Prompt 不是硬编码，而是模块化组装

 相关文件：

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/PromptAssembler.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/PromptTemplateLoader.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/ToolCapabilityFormatter.java`

 Prompt 被拆成 4 类资源：

 - 基础身份：`prompts/ai/base/identity.md`
 - 安全约束：`prompts/ai/base/guardrails.md`
 - 输出风格：`prompts/ai/base/output-style.md`
 - 角色提示：`prompts/ai/roles/*.md`
 - 运行时能力说明：`prompts/ai/runtime/*.md`

 ### 6.2 当前 Prompt 的特点

 从提示词资源可以看出，该模块具备以下特征：

 1. **明确身份**：AI 助手叫“小寓”，服务“寓见”租房平台
 2. **强业务边界**：只处理租房平台相关问题
 3. **工具优先**：房源、预约、收入等事实数据优先走工具查询
 4. **禁止编造**：没有工具结果时不能瞎编房源、价格、合同或经营数据
 5. **角色差异化**：租客、房东、管理员分别加载不同角色 Prompt

 这说明项目做的不是“随便接一个模型”，而是做了**面向业务场景的 Prompt 工程治理**。

 ---

 ## 7. 工具调用（Tool Calling）设计

 ### 7.1 工具工厂

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`

 它根据用户角色，动态返回当前对话可用的 `ToolCallback` 集合。

 本质上，这一层完成了：

 **LLM -> Spring AI Tool -> 业务 Service -> 真实业务数据**

 ### 7.2 当前已接入的工具

 #### 租客可用

 - `searchHouses`
 - `getHouseDetail`
 - `listMyAppointments`

 #### 房东可用

 - `searchHouses`
 - `getHouseDetail`
 - `getIncomeOverview`
 - `listMyAppointments`

 #### 管理员可用

 - `getPlatformIncomeOverview`

 ### 7.3 各工具作用

 #### 1）`searchHouses`

 作用：按城市、区县、预算、户型、整租/合租、关键词搜索房源，最多返回 5 条。  
 对 SSE 场景，还会实时发出房源卡片。

 #### 2）`getHouseDetail`

 作用：按房源 ID 查询房源详情，包括租金、面积、朝向、配套等。  
 在 SSE 场景下，也会推送结构化卡片。

 #### 3）`getIncomeOverview`

 作用：房东查看自己的经营指标，比如累计收入、本月收入、待收款、今日收入。

 #### 4）`getPlatformIncomeOverview`

 作用：管理员查看平台级经营指标。

 #### 5）`listMyAppointments`

 作用：查询当前用户相关预约记录，支持状态过滤和分页。

 ### 7.4 输入归一化

 #### `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/HouseSearchInputNormalizer.java`

 这是一个很值得答辩强调的点。  
 它会把自然语言搜索条件做标准化，例如：

 - “杭州西湖区” -> `city=杭州`，`district=西湖区`
 - “一室 / 一居 / 单间” -> `1室`
 - “整租 / 合租” -> 映射成后端标准字段

 这一步能显著降低大模型生成查询参数时的不稳定性。

 ---

 ## 8. 同步聊天与 SSE 流式聊天流程

 ## 8.1 同步聊天流程

 接口：`POST /ai/chat`

 执行过程：

 1. 前端发送 `question + sessionId`
 2. Controller 获取 `userId` 和 `role`
 3. 组装隔离会话 ID：`userId:sessionId`
 4. `AiChatServiceImpl.chat()` 构建系统提示词
 5. 根据角色注入工具集
 6. 绑定 `ChatMemory.CONVERSATION_ID`
 7. 通过 `ChatClient.prompt().call().content()` 获取完整回答
 8. 调用 `touchSession()` 更新会话标题、预览、活跃时间、消息数

 这个流程适合“普通一问一答”场景。

 ## 8.2 SSE 流式聊天流程

 接口：`POST /ai/stream/v2`

 执行过程：

 1. Controller 返回 `SseEmitter`
 2. Service 创建 `messageId`
 3. 用 `SseEventSender` 封装发送逻辑
 4. 把真正的 LLM 流消费任务提交到 `aiTaskExecutor`
 5. 虚拟线程内部开始调用 `promptSpec.stream().content()`
 6. 模型文本片段以 `text` 事件持续发送
 7. 工具返回的房源卡片以 `card` 事件穿插发送
 8. 对话结束后发送 `done`
 9. 异步回写会话元信息，并在有卡片时把卡片元数据持久化到 Redis

 ### 8.3 SSE 事件抽象

 相关文件：

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSender.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/dto/AiStreamEvent.java`

 当前后端落地的是一个**统一事件封装协议**，字段核心包括：

 - `messageId`
 - `type`
 - `data`
 - `ts`

 当前实现中的事件类型是：

 - `text`
 - `card`
 - `error`
 - `done`

 > 说明：`docs/ai-stream-v2.md` 中曾设计过更细粒度的 `part.delta` 等协议；而当前代码实现选择了更轻量、更易落地的单事件协议。这也体现了项目从设计稿到工程实现的渐进式收敛。

 ---

 ## 9. 对话记忆、会话管理与持久化

 ## 9.1 Redis Chat Memory

 核心文件：

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/memory/RedisChatMemory.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/common/constant/RedisKeyConstants.java`

 Redis 设计如下：

 ### 对话记忆 Key

 - Key：`rent:ai:chat:memory:{conversationId}`
 - 类型：`List`
 - 内容：每条消息按 JSON 存储
 - TTL：7 天
 - 最大长度：50 条

 设计意义：

 - 保证活跃对话上下文可续接
 - 用 `LTRIM` 控制上下文窗口，避免 BigKey 和 token 失控
 - 保留足够最近对话，提高 AI 连续交流体验

 ### 元数据能力

 `RedisChatMemory` 还支持写入 `METADATA` 类型数据，例如房源卡片。  
 这些元数据不会重新喂给模型，但可用于前端历史回放。

 ## 9.2 会话管理 Redis 结构

 核心文件：

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiSessionServiceImpl.java`
 - `docs/ai-session-redis.md`

 ### 会话元信息 Hash

 - Key：`rent:ai:chat:session:{userId}:{sessionId}`
 - 结构字段：
   - `title`
   - `createdAt`
   - `lastActiveAt`
   - `lastPreview`
   - `msgCount`
   - `deleted`

 ### 会话索引 ZSet

 - Key：`rent:ai:chat:sessions:{userId}`
 - member：`sessionId`
 - score：`lastActiveAt`

 ### 策略

 - 会话元信息 TTL：30 天
 - 会话列表按最近活跃时间倒序
 - 删除采用软删除
 - 历史消息优先从 Redis 读取
 - 索引缺失时支持从 memory key 自动回填

 这部分设计说明项目考虑到了“聊天产品”的真实使用场景，而不仅是一个演示接口。

 ## 9.3 MQ 异步归档到数据库

 核心文件：

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/publisher/AiMessageArchivePublisher.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/publisher/AiSessionArchivePublisher.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/listener/AiMessageArchiveConsumer.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/listener/AiSessionArchiveConsumer.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/common/constant/MqConstants.java`

 流程是：

 ```text
 对话写入 Redis
   -> 发布 MQ 消息
   -> Consumer 消费
   -> 持久化到 ai_message / ai_conversation 表
 ```

 关键点：

 - Exchange：`ai.exchange`
 - Routing Key：
   - `ai.message.persist`
   - `ai.session.upsert`
 - 消费端对重复消息做幂等处理（如 `DuplicateKeyException`）

 对应实体：

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/entity/AiMessage.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/entity/AiConversation.java`

 这种模式可以概括为：

 **Redis 负责热数据和低延迟，RabbitMQ 负责解耦，MySQL 负责长期存档。**

 ---

 ## 10. 安全与权限设计

 核心文件：

 - `backend/src/main/java/com/snowvictor/renthousebackend/common/config/SaTokenConfig.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/common/utils/UserContext.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`

 ### 10.1 登录保护

 AI 接口不在白名单中，因此默认需要登录才能访问。

 ### 10.2 SSE 特殊鉴权处理

 `SaTokenConfig` 中专门实现了 `SaInterceptorAsyncGuard`，解决两个问题：

 1. **SSE 异步线程阶段不再重复走 Sa-Token 上下文**，避免异步线程里获取请求上下文失败
 2. **SSE 未登录时返回真实 HTTP 401**，而不是普通业务包装响应

 这个点在工程上非常关键，因为 SSE 客户端是否能正确感知失败，依赖真实 HTTP 状态码。

 ### 10.3 用户隔离与线程安全

 - 会话 ID 实际使用 `userId:sessionId`
- 异步线程不直接依赖 `StpUtil` 重新取登录态
- `userId` 和 `role` 都在进入 Service 前显式传入

 这能避免跨线程场景下的身份丢失和会话串扰。

 ---

 ## 11. 这个 AI 模块的技术亮点

 如果答辩老师问“你的创新点或亮点是什么”，可以重点讲下面 7 个点：

 ### 亮点 1：角色化 AI 助手

 不是单一机器人，而是根据租客 / 房东 / 管理员加载不同 Prompt 和工具集合。

 ### 亮点 2：工具调用而不是幻觉回答

 房源、预约、收入等事实信息不靠模型猜，而是走业务工具查真实数据。

 ### 亮点 3：Redis + MQ + MySQL 的冷热分层

 - Redis：在线会话热数据
 - MQ：异步解耦
 - MySQL：归档存储

 兼顾了**响应速度**和**持久化能力**。

 ### 亮点 4：SSE 流式输出 + 结构化卡片

 回答不是单纯连续文本，还能在流式过程中插入房源卡片，增强交互体验。

 ### 亮点 5：虚拟线程承载流式任务

 使用 `Executors.newThreadPerTaskExecutor(Thread.ofVirtual())`，降低长连接流式对传统线程池的占用压力。

 ### 亮点 6：Prompt 模块化治理

 Prompt 被拆成身份、约束、风格、角色、能力说明等多个模板，维护性更强，也更适合后续扩展。

 ### 亮点 7：搜索条件归一化

 `HouseSearchInputNormalizer` 让大模型生成的自然语言条件变得更稳定、可执行。

 ---

 ## 12. 当前局限与可优化方向

 这一部分答辩时主动说出来，通常会显得更客观。

 ### 12.1 工具能力还偏少

 目前主要是只读能力：

 - 房源搜索
 - 房源详情
 - 预约查询
 - 收入查询

 还没有接入：

 - 创建预约
 - 合同查询
 - 账单查询
 - 报修处理
 - 支付相关操作

 ### 12.2 会话上下文窗口有限

 当前 Redis 只保留最近 50 条消息，TTL 为 7 天。  
 优点是可控，缺点是超长对话会丢失较早上下文。

 ### 12.3 历史消息目前偏 Redis 热存储优先

 当 Redis 到期后，前端历史回放能力会受影响；后续可以增强“从数据库归档恢复历史”的能力。

 ### 12.4 安全词配置还比较简单

 `SafeGuardAdvisor` 目前只是基础敏感词拦截，内容还比较示例化，后续可接更完善的审核策略。

 ### 12.5 管理员能力还不够丰富

 目前管理员只有平台收入概览，未来可扩展更多平台分析工具，例如房源上架趋势、成交趋势、区域热度等。

 ---

 ## 13. 答辩时可以直接说的总结版

 ### 13.1 30 秒版本

 我们的 AI 模块本质上是一个面向租房平台业务的智能助手系统。它不是简单调用大模型回答问题，而是把 Spring AI、Redis 会话记忆、SSE 流式输出、角色权限控制和业务工具调用结合起来，让 AI 能真正查询房源、预约和收入等真实数据，并通过 RabbitMQ 异步归档到数据库，从而兼顾实时交互和数据可追溯。

 ### 13.2 1 分钟版本

 这个 AI 模块的核心特点有三个。第一，它是角色化的，租客、房东、管理员看到的提示词和工具能力都不一样。第二，它是工具驱动的，像房源搜索、房源详情、预约记录和收入概览这些事实数据，都是 AI 通过业务工具查询得到的，不是模型自己编造。第三，它采用 Redis + RabbitMQ + MySQL 的分层架构，Redis 保存实时会话上下文，RabbitMQ 做异步解耦，MySQL 做长期归档。同时它还支持 SSE 流式输出和房源卡片交错返回，所以整体上已经不是一个 Demo，而是具备平台业务落地能力的 AI 子系统。

 ---

 ## 14. 答辩关键词 / PPT 关键词

 下面这些词可以直接放到 PPT：

 - Spring AI
 - ChatClient
 - Advisor Chain
 - MessageChatMemoryAdvisor
 - Redis Chat Memory
 - SSE 流式输出
 - SseEmitter
 - 虚拟线程
 - Tool Calling
 - 角色化智能助手
 - Prompt 模块化
 - 会话隔离
 - Redis List / Hash / ZSet
 - RabbitMQ 异步归档
 - MySQL 长期存档
 - 结构化卡片回传
 - 输入归一化
 - 业务事实查询

 ---

 ## 15. 核心代码定位清单（答辩时可快速展示）

 ### 对话入口

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiSessionController.java`

 ### 核心服务

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiSessionServiceImpl.java`

 ### AI 配置与记忆

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/memory/RedisChatMemory.java`

 ### 提示词工程

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/PromptAssembler.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/PromptTemplateLoader.java`
 - `backend/src/main/resources/prompts/ai/`

 ### 工具调用

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/HouseSearchInputNormalizer.java`

 ### SSE 流式协议

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSender.java`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/dto/AiStreamEvent.java`

 ### 异步归档

 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/publisher/`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/listener/`
 - `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/entity/`

 ---

 ## 16. 最后一段总评

 总体来看，这个 AI 模块已经形成了一个比较完整的业务闭环：  
 **前端发起自然语言提问 -> AI 根据角色加载能力 -> 调业务工具取真实数据 -> Redis 维持上下文和会话状态 -> SSE 实时返回结果 -> RabbitMQ 异步归档到数据库。**

 所以它的价值不只是“接了一个大模型”，而是**把大模型真正接入到了租房平台业务系统中**。
