# AI 链路优化任务书

> **项目**：rentHouse-admin-h5-backend
> **模块**：`backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/`
> **作者**：@MoYuan
> **创建日期**：2026-04-17
> **版本**：v1.0

---

## 0. 背景与目标

当前 AI 链路基于 **Spring AI 1.1.x + OpenAI 兼容端点（DeepSeek-V3.2）**，已具备：
ChatClient Advisor 链 / Redis 对话记忆 / 分角色 Tool Calling / v2 事件流协议 / MQ 异步落库。

但在**合规、成本、产品能力、工程化**四个维度仍有明显短板。本任务书将优化工作拆为三期，明确目标、交付物、验收标准与工时预估。

### 北极星指标

| 指标 | 当前 | 一期目标 | 二期目标 | 三期目标 |
|---|---|---|---|---|
| 敏感词/注入拦截率 | ~0% | ≥ 99% | ≥ 99.5% | ≥ 99.9% |
| 单日单用户 Token 超限率 | 无限制 | 100% 可控 | — | — |
| Tool 调用成功率 | 未度量 | 可观测 | ≥ 95% | ≥ 98% |
| 模糊语义问题命中率 | ~0%（无 RAG） | — | ≥ 70% | ≥ 85% |
| 首 Token 延迟 P95 | 未度量 | 可观测 | ≤ 1.5s | ≤ 1.0s |
| 长会话（>20 轮）答非所问率 | 高 | — | ≤ 15% | ≤ 5% |

---

## 1. 一期：合规与成本护栏（Must Have）

**工期**：1.5 周（7–10 人日）
**目标**：消除合规风险，建立成本可控闭环，补齐可观测性底座。

### 1.1 真实内容安全（P0）

**问题**：`AiConfig.java:58` 的 `SafeGuardAdvisor` 使用 `"敏感词1"/"敏感词2"` 占位符，无任何实际过滤能力；对 Prompt Injection（"忽略之前所有指令"）完全无防护。

**交付物**：

- [ ] `ContentModerationService` 接口 + 双实现：
  - `LocalDfaModerationService`（默认）：从 `resources/moderation/sensitive-words.txt` 加载 DFA 词库，支持运行时热更新（监听 Redis Pub/Sub）
  - `AliyunModerationService`（可选）：接入阿里云内容安全 API，配置化开关
- [ ] 自定义 `ModerationAdvisor` 替换 `SafeGuardAdvisor`：
  - 入参检测：拒绝命中的请求，返回标准化 `ModerationBlockException`
  - 出参检测（流式）：按 `\n\n` 分段缓冲检测，命中则中断流并补发 `event:moderation_block`
- [ ] `PromptInjectionDetector`：正则/关键短语匹配（"忽略以上"、"你现在是"、"system prompt"、"role:"）+ LLM 分类器（可选）
- [ ] 审计日志：命中记录写入 `ai_moderation_log` 表（user_id / content_hash / rule_id / action）

**验收标准**：
1. 黄金集 50 条恶意样本（涉黄涉赌/注入/越狱）拦截率 ≥ 98%
2. 正常样本误报率 ≤ 1%
3. 拦截动作对用户可见、对审计可追溯

**涉及文件**：
- 新增 `modules/ai/moderation/` 子包
- 修改 `AiConfig.java`、`AiChatServiceImpl.java`

---

### 1.2 多级限流 + Token 计量（P0）

**问题**：无任何限流，DeepSeek 成本不可控；`ChatResponse.Usage` 未被采集，无法知晓单请求/单用户 Token 消耗。

**交付物**：

- [ ] **Controller 层 QPS 限流**：`@AiRateLimit(qps=1, daily=100)` 注解 + AOP
  - 存储：Redis（Lua 脚本保证原子性）
  - 维度：`ai:rate:{userId}:{yyyyMMdd}`
- [ ] **Service 层 Token 预算**：
  - 单次输入 ≤ 4K tokens（超出截断历史消息）
  - 单用户单日 ≤ 50K total tokens（超出返回友好提示）
  - 通过 `ChatResponse.getMetadata().getUsage()` 实时累加到 Redis
- [ ] **Token 账单表** `ai_token_usage`：
  ```sql
  id / user_id / session_id / model / input_tokens / output_tokens / cost_cents / created_at
  ```
- [ ] **超限降级**：返回业务码 `AI_QUOTA_EXCEEDED`，不抛 5xx
- [ ] 管理员查询接口：`GET /admin/ai/usage?userId=&dateRange=`

**验收标准**：
1. 用户 QPS 超 1 时第 2 个请求被拒，Retry-After 头返回
2. 单日累计 Token 超 50K 时拒绝新请求，友好提示可见
3. `ai_token_usage` 表数据与模型返回的 usage 对账误差 ≤ 1%

**涉及文件**：
- 新增 `modules/ai/ratelimit/`、`modules/ai/billing/`
- 修改 `AiChatController.java`、`AiChatServiceImpl.java`

---

### 1.3 Tool 越权校验（P0）

**问题**：`buildGetHouseDetailTool` 不校验 `houseId` 归属；房东 Tool 可查询他人数据（读场景影响小，未来写场景致命）。

**交付物**：

- [ ] `ToolAccessChecker` 接口 + 标准实现：
  - `checkHouseAccess(userId, role, houseId)`：房东只能访问自有房源
  - `checkAppointmentAccess(userId, role, appointmentId)`
- [ ] 所有 Tool 构建函数入口调用 checker，越权时返回标准化错误字符串"您无权访问该资源"
- [ ] 单元测试覆盖三种角色 × 五种资源类型 = 15 个用例

**验收标准**：
1. 房东 A 用 AI 查询房东 B 的房源详情 → 返回无权提示
2. 所有 Tool 都接入 checker（grep 校验）

**涉及文件**：
- 新增 `modules/ai/security/ToolAccessChecker.java`
- 修改 `AiToolProvider.java`

---

### 1.4 可观测性底座（P1）

**问题**：仅 `log.debug`，无 Micrometer 指标；无法判断模型质量退化或 Tool 异常率飙升。

**交付物**：

- [ ] Micrometer 指标：
  - `ai.request.count{role, model, status}`
  - `ai.tokens.total{type=input|output, model}`
  - `ai.first_token_latency{percentile}`（流式专用）
  - `ai.tool.call{name, success}`
  - `ai.moderation.block{rule}`
- [ ] 结构化 MDC：`traceId` / `userId` / `sessionId` / `role` 贯穿整条链路
- [ ] Grafana 看板（JSON 导出物入库）：请求量、Token 消耗、延迟分位、Tool 成功率、拦截趋势
- [ ] 日志采样：调低 `log.debug` 频率，关键事件升级为 `log.info` 结构化输出

**验收标准**：
1. `/actuator/prometheus` 暴露上述所有指标
2. Grafana 看板可跑通，数据与业务实际一致
3. MDC 在 Reactor 异步线程里不丢失（通过 `ContextHolder` 传递）

**涉及文件**：
- 新增 `modules/ai/observability/`
- 修改 `AiChatServiceImpl.java`、`AiToolProvider.java`

---

## 2. 二期：产品能力升级（Should Have）

**工期**：3–4 周（15–20 人日）
**目标**：从"能用"迈向"好用"，补齐 RAG、Memory 智能化、Tool 闭环、流式体验。

### 2.1 RAG 知识库（P1）

**问题**：Tool 只能处理结构化查询，无法回答"带电梯的南向两居""靠近地铁 2 号线的合租房"等语义问题。

**交付物**：

- [ ] **向量库**：PostgreSQL + `pgvector` 扩展（新起独立实例）
- [ ] **索引表设计**：
  ```sql
  ai_vector_doc (id, source_type, source_id, chunk_text, embedding VECTOR(1024), metadata JSONB, created_at)
  -- source_type: house_desc | community_intro | faq | policy
  ```
- [ ] **Embedding 服务**：Spring AI `EmbeddingModel`（DeepSeek / 阿里云 DashScope / BGE 本地）
- [ ] **索引管道**：
  - 新房源发布 → MQ → 异步切片 + Embedding + 入库
  - FAQ / 政策文档：Admin 后台批量导入接口
- [ ] **检索 Advisor**：自定义 `RentHouseRagAdvisor`
  - 按城市/adcode 做 metadata 过滤（避免跨城召回）
  - Top-K = 5，相似度阈值 0.75
  - 命中后以 `<context>...</context>` 拼入 Prompt
- [ ] **混合检索策略**（写入 `tool-policy.md`）：
  - 结构化条件（价格、户型数）→ 优先 Tool
  - 语义描述（环境、氛围、设施）→ 优先 RAG
  - 复合问题 → 先 Tool 缩小范围，再 RAG 精排

**验收标准**：
1. 黄金集 30 条语义问题，命中率 ≥ 70%
2. RAG 查询 P95 延迟 ≤ 300ms
3. 房源上架后 1 分钟内完成索引

**涉及文件**：
- 新增 `modules/ai/rag/` 子包
- 新增 schema `rent_ai.ai_vector_doc`

---

### 2.2 Memory 智能压缩（P1）

**问题**：`RedisChatMemory.MAX_LIST_SIZE = 50` 硬裁剪，长会话上下文丢失严重；会话标题仅用首句截断。

**交付物**：

- [ ] `RollingSummarizer` 组件：
  - 会话消息数 > 20 时触发
  - 调用小模型（Haiku / deepseek-lite）将最老的 10 轮压缩为 1 条 `SYSTEM` 摘要消息
  - 替换原始消息，保留近 10 轮原文
- [ ] Summary 存储：Redis 单独 key `rent:ai:chat:summary:{conversationId}`，TTL 随主 key
- [ ] `RedisChatMemory.get()` 返回顺序：`[system_summary, ...recent_messages]`
- [ ] 会话标题生成：用小模型基于首 3 轮生成 15 字内标题，替换 `touchSessionMeta` 的截断逻辑

**验收标准**：
1. 30 轮对话场景，LLM 回答仍能引用第 5 轮的事实 ≥ 80%
2. 压缩操作异步执行，不阻塞主流式响应
3. 会话标题可读性人工评测 ≥ 4/5 分

**涉及文件**：
- 新增 `modules/ai/memory/RollingSummarizer.java`
- 修改 `RedisChatMemory.java`、`AiSessionServiceImpl.java`

---

### 2.3 Tool 闭环补齐（P1）

**问题**：租客/房东/管理员 Tool 均有 TODO 项，AI 无法闭环完成"预约→看房→签约→付款"全链路。

**交付物**：

| 角色 | 新增 Tool | 写操作标记 |
|---|---|---|
| 租客 | `createAppointment` / `cancelAppointment` / `listMyBills` / `listMyAgreements` | 需确认 |
| 房东 | `listMyHouses` / `getHouseStats` / `confirmAppointment` / `listExpiringAgreements` | 需确认 |
| 管理员 | `listPendingAudits` / `auditHouse` / `listHighRiskUsers` | 需确认 |

- [ ] **写操作二次确认协议**：
  - Tool 返回 `{ pendingAction: "createAppointment", params: {...}, confirmToken: "xxx" }`
  - 前端弹框展示 params，用户确认后带 `confirmToken` 重发
  - 后端校验 token（Redis TTL 5 分钟），执行真实操作
- [ ] 所有新 Tool 走 `ToolAccessChecker`（一期成果）
- [ ] 失败路径不返回"暂时不可用"字符串，改为抛 `ToolExecutionException`，由 Advisor 统一转成 `event:tool_error`

**验收标准**：
1. 租客可通过 AI 完成"找房→预约→查预约→取消"全链路
2. 写操作未确认前不落库（通过审计日志验证）

**涉及文件**：
- 修改 `AiToolProvider.java`（大量新增）
- 新增 `modules/ai/tools/confirm/ConfirmTokenService.java`

---

### 2.4 流式协议强化（P2）

**问题**：SSE 长连接无心跳、断线不可恢复，弱网/移动端体验差；v1/v2 两套实现重复 ~70 行。

**交付物**：

- [ ] 废弃 `chatStream` v1，保留 `chatStreamV2` 为唯一实现
- [ ] 抽取 `StreamEventBuilder`，收敛 `buildEventJson` 重复代码
- [ ] **心跳事件**：每 15s 发送 `event:heartbeat`，客户端据此判活
- [ ] **断点续传**：
  - 每个事件携带 `seq` 和持久化标记
  - 客户端重连时带 `Last-Event-ID` 头
  - 服务端从 Redis 缓存中（TTL 60s）重放该 seq 之后的事件
- [ ] **背压保护**：`limitRate(128)` + 缓冲上限，防止慢客户端拖垮线程

**验收标准**：
1. 模拟断网 5s → 自动重连 → 无内容丢失
2. 心跳在 15±2s 内到达
3. v1 接口完全下线（Controller 删除），客户端已切换

**涉及文件**：
- 修改 `AiChatController.java`、`AiChatServiceImpl.java`
- 新增 `modules/ai/stream/StreamEventBuilder.java`、`StreamResumeCache.java`

---

## 3. 三期：工程化与可演进（Nice to Have）

**工期**：1.5–2 周（8–12 人日）
**目标**：多模型路由、Prompt 工程化、评测回归、前后端类型一致性。

### 3.1 多模型路由（P2）

- [ ] `ModelRouter` 接口 + 规则引擎：
  - 简单问答（输入 < 200 字、无 Tool 命中） → `deepseek-lite` / `haiku`
  - 复杂 Tool 调用 → `deepseek-v3.2` / `sonnet`
  - 长文总结（> 4K 上下文） → `deepseek-v3.2`
- [ ] 配置化：`application.yml` `ai.router.rules[]`，支持 Nacos 热更新
- [ ] 降级：主模型超时/限流 → 自动切备用模型（记录告警）

**验收**：规则变更无需重启；备用模型可通过埋点观察切换次数。

---

### 3.2 Prompt 工程化（P2）

**问题**：当前 `String.replace("{var}", value)` 遇到用户输入含 `{` 会破坏渲染；无条件分支/循环。

- [ ] 模板引擎切换：Pebble / Mustache（推荐 Pebble，JVM 友好）
- [ ] 转义 + 条件 + 循环支持
- [ ] Prompt 版本化：`prompts/ai/v1/...` → `v2/...`，通过配置切换
- [ ] Admin 预览接口：`POST /admin/ai/prompt/preview` 输入角色/变量 → 返回最终 Prompt

**验收**：用户输入含特殊字符不破坏模板；两个版本可 A/B 切换。

---

### 3.3 评测与回归（P2）

- [ ] **黄金集**：100 条典型问题 × 期望 Tool 调用序列 + 期望回答要点
- [ ] **评测脚本**：`scripts/ai-eval.py`（或 Java 单测），跑一遍输出：
  - Tool 召回率 / 精确率
  - 回答覆盖要点命中率（LLM-as-Judge）
  - 幻觉率（人工抽检 10%）
- [ ] **CI 集成**：每次 Prompt / 模型变更触发，指标下降 > 5% 阻断合并

**验收**：CI 流水线跑通；基线报告纳入代码仓库。

---

### 3.4 前后端类型一致性（P3）

- [ ] `AiStreamPartType` 枚举：`markdown_text` / `house_card` / `appointment_card` / `tool_error` / `heartbeat` / `moderation_block`
- [ ] `HouseCardPayload` 等强类型 DTO 替换当前 `Map<String, Object>`
- [ ] OpenAPI / TypeScript 类型自动生成（openapi-typescript），前端直接消费

**验收**：前端移除手写类型；新增事件类型时前后端一处改动同步。

---

## 4. 依赖与风险

### 技术依赖

| 依赖 | 引入阶段 | 备注 |
|---|---|---|
| PostgreSQL 16 + pgvector | 二期 | 独立实例，不污染主业务 MySQL |
| Micrometer + Prometheus + Grafana | 一期 | 基础设施 |
| Pebble / Mustache | 三期 | 轻依赖 |
| 阿里云内容安全 SDK（可选） | 一期 | 付费，视预算决定 |

### 风险清单

| 风险 | 影响 | 缓解 |
|---|---|---|
| 内容安全误报率过高 | 用户体验受损 | 一期先用宽松策略 + 审计日志回放调优 |
| pgvector 索引膨胀 | 存储/查询变慢 | 分区 + 定期 REINDEX + 冷数据归档 |
| 多模型路由配置漂移 | 线上行为不可预期 | 配置强校验 + 灰度发布 |
| Token 预算引发用户投诉 | 付费用户流失 | 分级配额（普通/VIP）+ 充值通道 |
| Reactor MDC 传递遗漏 | 链路追踪断裂 | ContextHolder + 单元测试覆盖 |

---

## 5. 里程碑与排期

```
W1    W2    W3    W4    W5    W6    W7
│─一期─│         │───── 二期 ─────│──三期──│
 合规+成本+观测   RAG+Memory+Tool  路由+Prompt+评测
```

| 里程碑 | 交付 | 关键验收 |
|---|---|---|
| M1 (W1.5) | 一期全部完成 | 50 条恶意样本拦截 ≥ 98%；限流生效；看板可视 |
| M2 (W4) | RAG + Memory + 新 Tool 上线 | 语义命中 ≥ 70%；长会话回答质量达标 |
| M3 (W5.5) | 流式 v2 统一 + 断点续传 | 断网 5s 内可恢复 |
| M4 (W7) | 多模型路由 + 评测 CI | 黄金集基线建立；Prompt 引擎切换完成 |

---

## 6. 验收清单（Definition of Done）

整体项目完成需满足：

- [ ] 一期所有 P0 任务通过验收，生产环境灰度 7 天无 P1+ 故障
- [ ] 二期 RAG 命中率、长会话质量达到北极星指标
- [ ] 三期评测 CI 跑通，基线报告入库
- [ ] 所有新增类/接口含 Javadoc 与单元测试（覆盖率 ≥ 70%）
- [ ] `docs/ai-module-*.md` 更新至最新架构
- [ ] Grafana 看板导出 JSON 入仓
- [ ] 关键决策（模型选型、向量库选型、限流阈值）写入 `docs/refactor/ai-adr.md`

---

## 7. 开工前置（Kick-off Checklist）

- [ ] 确认 DeepSeek / 备选模型账号与预算上限
- [ ] 申请 PostgreSQL 实例（二期需要）
- [ ] Grafana / Prometheus 接入权限
- [ ] 内容安全策略（本地 DFA / 云服务）决策
- [ ] 限流阈值（QPS / 日 Token）决策 — **建议先保守再放开**
- [ ] 前端同学评估 v1 下线时间窗 + 事件协议扩展的联调工作量

---

**附录 A：当前代码基线关键文件**

| 文件 | 职责 | 本次是否改动 |
|---|---|---|
| `AiConfig.java` | Advisor 链装配 | ✅ 一期重写 SafeGuardAdvisor |
| `AiChatServiceImpl.java` | 主链路 | ✅ 全期多次改动 |
| `AiChatController.java` | HTTP/SSE 入口 | ✅ 二期废弃 v1 |
| `RedisChatMemory.java` | 会话记忆 | ✅ 二期引入 Summary |
| `AiToolProvider.java` | Tool 工厂 | ✅ 一期加 checker、二期大量扩展 |
| `PromptAssembler.java` | Prompt 组装 | ✅ 三期切换模板引擎 |
| `prompts/ai/**` | Prompt 模板 | ✅ 三期版本化 |

（完）
