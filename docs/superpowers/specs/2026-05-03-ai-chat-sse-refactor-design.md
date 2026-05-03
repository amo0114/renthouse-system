# AI 对话模块：SSE + 虚拟线程重构设计

| 字段 | 值 |
|---|---|
| 日期 | 2026-05-03 |
| 状态 | Approved（经 5 轮交叉审阅） |
| 范围 | backend AI 模块 + h5 前端 AI 模块 |
| Owner | MoYuan |
| 关联文档 | （后续）`docs/superpowers/plans/2026-05-03-ai-chat-sse-refactor-plan.md` |

---

## 1. 背景与目标

### 1.1 现状问题

当前 AI 对话模块基于 Spring AI `ChatClient.stream()` + Reactor `Flux<String>` 实现 SSE 流式返回，附带以下结构性问题：

1. **事件协议过细**：v2 协议有 6 种事件（`message.start / message.done / part.start / part.delta / part.done / done`），前端 reducer 分支冗余，状态机层级嵌套，论文里难讲清楚。
2. **Tool 调用结果靠"共享 List 副作用"传递**：`AiToolProvider.ToolBundle.houseCards` 是 Tool lambda 闭包写入的可变集合，Service 在 `Flux.defer` 里等流结束后批量补发 `house_card` 事件，导致**所有结构化卡片只能出现在文字之后**。
3. **Reactor 与 Servlet ThreadLocal 体系冲突**：`/ai/stream` 与 `/ai/stream/v2` 必须从 Sa-Token 拦截器中排除（`SaHolder.getRequest()` 在异步线程上失效），鉴权被迫挪到 Controller 内手动 `StpUtil.checkLogin()`，破坏了"拦截器统一鉴权"的工程一致性。
4. **死代码遗留**：`/ai/stream` v1 端点已不被前端调用但仍存在，与 v2 共存造成接口语义模糊。
5. **Markdown 流式渲染存在闪跳**：流式过程中如果 LLM 已写下 ` ``` ` 但闭合 fence 还未到达，marked 会按代码块渲染，造成视觉跳动。

### 1.2 重构目标

- **大道至简**：协议、抽象、调用链路尽可能简化，避免企业级过度工程。
- **答辩友好**：每个设计决策可在 1-2 句话内讲清楚，论文章节直接可写。
- **零功能回退**：现有功能（流式、Tool Calling、历史卡片、会话管理、鉴权）行为保持或更优。
- **局部可控**：所有改动局限在 AI 模块 + Sa-Token 配置 + JDK 升级，不波及其他业务。

### 1.3 非目标

- 不引入企业级架构（DDD、复杂状态机、注册表 / 装饰器 / 责任链）。
- 不重写 Spring AI 集成方式。
- 不优化模型路由 / 多供应商容错（这是企业级方向，超出毕设范围）。

---

## 2. 锁定决策

### 2.1 七项核心决策

| # | 决策 | 取舍依据 |
|---|---|---|
| D1 | JDK 17 → 21 | 启用虚拟线程；Spring Boot 3.4 已支持；论文亮点 |
| D2 | SSE 协议单一事件 `{messageId, type, data, ts}` | 4 种 `type`：`text / card / error / done` |
| D3 | Tool 卡片**实时交错**而非尾部批发 | 演示效果优；架构上消除"共享 List 副作用" |
| D4 | `/ai/stream/v2` URL **原地替换**（不引 v3） | 前端 URL 零改动；v1 端点同期删除 |
| D5 | Sa-Token 拦截器 **+ DispatcherType + SSE 路径双守卫**统一处理 | 删除 Controller 手动鉴权；ASYNC 短路精确到 SSE |
| D6 | Spring `@Bean ExecutorService aiTaskExecutor` 管 SSE 主流程 + `Thread.ofVirtual().start()` 处理边缘任务 | 主流程可控可回收；边缘任务（会话元更新、卡片持久化）不阻塞 |
| D7 | **仅** SSE 模块用虚拟线程，**不**启用 `spring.threads.virtual.enabled` | 影响范围最小，验证容易 |

### 2.2 设计补丁登记（自审 5 轮共 22 处）

| 编号 | 类别 | 补丁内容 |
|---|---|---|
| P1 | Sa-Token | `SaInterceptor` 直接读 `SaHolder.getRequest()`，需要包 `HandlerInterceptor` 守卫层 |
| P2 | Sa-Token | SSE 端点鉴权失败必须返回 **真实 HTTP 401**（非 200+code=401），否则前端解析为空流 |
| P3 | Sa-Token | DispatcherType.ASYNC 短路必须**限定到 SSE 路径**（写法 `if (ASYNC && isSseEndpoint) return true; 然后 fall through`），避免未来新 async endpoint 误绕过；**严禁** `return isSseEndpoint(req)`（会让非 SSE ASYNC 直接被阻塞） |
| P4 | Sa-Token | 路径判断需剥离 `contextPath`（兼容网关前缀） |
| P5 | Tool | `AiToolProvider.PromptCapability` 保留为内部 record（`ToolCapabilityFormatter` import 不变） |
| P6 | Tool | `getTools` 双入口：`(role, userId)` 用 NOOP sender；`(role, userId, sender)` 给 SSE |
| P7 | Tool | Tool 内循环短路必须用 `for + break`，**不能用 `forEach + return`** |
| P8 | Sender | `SseEventSender.NOOP.text/card` 返回 `true`、`isClosed()=false` |
| P9 | Sender | `card()` 必须 `send` 成功后才 `emittedCards.add`，否则历史会含未发出的卡片 |
| P10 | Sender | `closed` 标记必须在同一 synchronized 块内置位；任何失败（含 IOException 与泛 Exception）都置 `closed=true`，避免后续 `done()` 重复触发或日志 spam |
| P11 | Service | catch 分支必须显式 `emitter.complete()`，否则前端等到超时 |
| P12 | Service | 客户端断连用 `takeUntil` 取消上游订阅；验收文案："尽早取消模型流消费"（不保证底层 HTTP 已停） |
| P13 | Bean | `aiTaskExecutor` Bean 加 `destroyMethod = "close"`，返回类型 `ExecutorService` |
| P14 | 历史 | sender 内部 `emittedCards` 缓冲 + Service 在 `done()` 后 `Thread.ofVirtual()` 异步 `redisChatMemory.addMetadata` |
| P15 | 前端 | sseClient 用 `evt.type` 判终态 + `terminalSeen` 标记，store 配合"仅 streaming → done"防覆盖 error |
| P16 | 前端 | 用稳定本地 `id` + `backendMessageId?` 替代 ID swap |
| P17 | 前端 | `renderMarkdown` 内置 2KB threshold + `balanceFences` 围栏兜底 |
| P18 | 前端 | `regenerate` 拆出 `startAssistantStream` 内部方法，避免重复创建 user 消息 |
| P19 | 前端 | `AiMessageItem` 操作按钮提到 message 级别（不绑最后 segment） |
| P20 | 前端 | `sseClient.connect` 返回的 `AbortController` 必须保存到 `streamState.abortController`，否则 `cancelStreaming()` / 切会话失效 |
| P21 | 前端 | 401 处理复用 axios `handleAuthInvalid` 等价逻辑：在现有 `h5/src/utils/auth.js` 中**追加** `notifyAuthInvalid()` 函数（**不**新建 `auth.ts`，避免与现有 `@/utils/auth` 解析冲突），`request.js` 与 `useAiChatStore.ts` 共用 |
| P22 | 前端 | `AiMessageList.vue` 显式列入"改"清单：`AiMessageWithParts` → `AiMessage`（line 10/16/112） |

---

## 3. 整体架构

### 3.1 数据流

```
┌─────────────────────────────────────────────────────────────┐
│  Servlet 线程（DispatcherType = REQUEST）                    │
│  ① SaInterceptorAsyncGuard.preHandle()                       │
│       → REQUEST 路径 → 委托 SaInterceptor → ThreadLocal 设置 │
│       → 鉴权通过                                              │
│  ② AiChatController.chatStreamV2(dto)                        │
│       userId = StpUtil.getLoginIdAsLong() (此处 ThreadLocal 有效)
│       return aiChatService.chatStreamV2(...)                 │
│  ③ Service 构造 SseEmitter + SseEventSender(messageId)       │
│  ④ aiTaskExecutor.execute(asyncTask)  ← 提交虚拟线程          │
│  ⑤ return emitter；Servlet 线程释放                          │
└─────────────────────────────────────────────────────────────┘
                         ↓
┌─────────────────────────────────────────────────────────────┐
│  虚拟线程（aiTaskExecutor 管理）                              │
│  ① aiToolProvider.getTools(role, userId, sender) 装配工具     │
│  ② chatClient.prompt()...stream().content()                  │
│       .takeUntil(chunk -> { sender.text(chunk); 客户端断连?; })│
│       .blockLast();   ← Reactor 仅此一行                      │
│       · LLM 触发 Tool 时同步执行 Tool lambda                  │
│       · Tool 内 for 循环逐条 sender.card(...) 立即 emit       │
│  ③ sender.done()                                             │
│  ④ emitter.complete()                                        │
│  ⑤ Thread.ofVirtual().start(() -> touchSessionMeta(...))     │ ← 边缘
│  ⑥ Thread.ofVirtual().start(() -> redisChatMemory             │ ← 边缘
│           .addMetadata(sessionId, "house_cards",               │
│                        sender.emittedCards()))                 │
└─────────────────────────────────────────────────────────────┘
                         ↓ (emitter.complete 时)
┌─────────────────────────────────────────────────────────────┐
│  ASYNC dispatch（async dispatcher 线程）                      │
│  · DispatcherType.ASYNC && isSseEndpoint(req) → return true   │
│    （仅 SSE 短路；非 SSE async 仍走正常拦截器）                 │
│  · Spring 完成响应清理                                        │
└─────────────────────────────────────────────────────────────┘
```

### 3.2 关键抽象

| 名称 | 层 | 职责 |
|---|---|---|
| `AiStreamEvent` | DTO | 单一事件结构；4 字段 `{messageId, type, data, ts}` |
| `SseEventSender` | 后端基础设施 | 事件序列化、并发互斥、断连吞掉、卡片缓冲、终态原子化 |
| `SaInterceptorAsyncGuard` | 鉴权 | DispatcherType + SSE 路径双守卫；SSE 端点真 HTTP 401 |
| `aiTaskExecutor` | 后端基础设施 | 虚拟线程池 Bean，`destroyMethod="close"` |
| `Segment` | 前端 domain | 时间线条目：`text / card / error` 三种 kind |
| `AiMessage` | 前端 domain | 持有 `segments[]`、稳定本地 `id`、可选 `backendMessageId` |
| `applyStreamEvent` | 前端 domain | 单一 reducer，4 case；text 同段累加 / 新开段；其余直接 push |
| `renderMarkdown` | 前端基础设施 | 2KB threshold + `balanceFences` 围栏兜底 |

---

## 4. 后端详细设计

### 4.1 文件改动总览

| 文件 | 操作 | 关键变化 |
|---|---|---|
| `backend/pom.xml` | 改 | `<java.version>17</java.version>` → `21`；建议改 `<release>` 替代 `<source>/<target>` |
| `backend/Dockerfile` | 改 | `eclipse-temurin-17` → `eclipse-temurin-21`（build + runtime 两处） |
| `modules/ai/dto/AiStreamEvent.java` | 新建（重命名 DTO） | record，4 字段 |
| `modules/ai/dto/AiStreamEventDTO.java` | 删 | 整文件 |
| `modules/ai/stream/SseEventSender.java` | 新建 | 事件发射抽象 |
| `modules/ai/config/AiConfig.java` | 改 | 增 `aiTaskExecutor` Bean |
| `modules/ai/tools/AiToolProvider.java` | 重构 | 双入口 getTools；删 ToolBundle / ToolRegistration |
| `modules/ai/service/AiChatService.java` | 改 | `chatStreamV2` 返回 SseEmitter；删 `chatStream`(v1) |
| `modules/ai/service/impl/AiChatServiceImpl.java` | 重写 chatStreamV2 + 删 v1 + 删 buildEventJson | 核心实现 |
| `modules/ai/controller/AiChatController.java` | 简化 | 删手动 checkLogin + 删 v1 端点 |
| `common/config/SaTokenConfig.java` | 改 | 包 `SaInterceptorAsyncGuard`；移除 v1/v2 排除项 |

### 4.2 `AiStreamEvent` 协议结构

```java
// backend/.../modules/ai/dto/AiStreamEvent.java
public record AiStreamEvent(
    String messageId,
    String type,        // text | card | error | done
    Object data,
    Long ts
) {}
```

砍掉旧字段：`version / event / partId / role / partType / seq / payload`。

### 4.3 `SseEventSender`

```java
@Slf4j
public class SseEventSender {

    /** 同步场景占位实例（chat() 调用 getTools 时使用，不触发短路） */
    public static final SseEventSender NOOP = new SseEventSender(null, null, "noop") {
        @Override public boolean text(String c)   { return true;  }
        @Override public boolean card(Object d)   { return true;  }
        @Override public void error(String m)     {}
        @Override public void done()              {}
        @Override public boolean isClosed()       { return false; }
        @Override public List<Object> emittedCards() { return List.of(); }
    };

    private final SseEmitter emitter;
    private final ObjectMapper mapper;
    private final String messageId;
    private final List<Object> emittedCards = new ArrayList<>();
    private volatile boolean closed = false;

    public SseEventSender(SseEmitter emitter, ObjectMapper mapper, String messageId) {
        this.emitter = emitter;
        this.mapper = mapper;
        this.messageId = messageId;
    }

    /** @return false 表示流已关闭（断连），调用方应短路 */
    public boolean text(String chunk) { return send("text", chunk, false); }

    public boolean card(Object data) {
        boolean sent = send("card", data, false);
        if (sent) {
            synchronized (this) { emittedCards.add(data); }   // 仅成功发出才入历史
        }
        return sent;
    }

    public void error(String msg) { send("error", msg, true); }
    public void done()            { send("done",  null, true); }

    public boolean isClosed() { return closed; }

    public synchronized List<Object> emittedCards() {
        return List.copyOf(emittedCards);
    }

    private synchronized boolean send(String type, Object data, boolean terminal) {
        if (closed) return false;
        try {
            String json = mapper.writeValueAsString(
                new AiStreamEvent(messageId, type, data, System.currentTimeMillis()));
            emitter.send(SseEmitter.event().data(json));
            if (terminal) closed = true;
            return true;
        } catch (IOException e) {
            closed = true;
            log.debug("SSE client disconnected, messageId={}", messageId);
            return false;
        } catch (Exception e) {
            closed = true;          // ★ 任何失败（含序列化异常）都关闭，避免后续 done() 重复触发与日志 spam
            log.error("SSE send failed, messageId={}", messageId, e);
            return false;
        }
    }
}
```

### 4.4 虚拟线程池 Bean

```java
// AiConfig.java
@Bean(name = "aiTaskExecutor", destroyMethod = "close")
public ExecutorService aiTaskExecutor() {
    return Executors.newThreadPerTaskExecutor(
        Thread.ofVirtual().name("ai-task-", 0).factory()
    );
}
```

仅 AI 模块依赖；Spring 上下文销毁时调 `close()` 回收。

### 4.5 `AiToolProvider` 重构

```java
@Component
@RequiredArgsConstructor
public class AiToolProvider {

    public record PromptCapability(String title, String summary) {}

    private final HouseService houseService;
    private final IncomeService incomeService;
    private final AppointmentService appointmentService;

    private static final Map<String, PromptCapability> CAPABILITY_MAP = Map.of(
        "searchHouses",              new PromptCapability("房源搜索",     "可根据城市..."),
        "getHouseDetail",            new PromptCapability("房源详情",     "可在已知..."),
        "getIncomeOverview",         new PromptCapability("收入概览",     "..."),
        "getPlatformIncomeOverview", new PromptCapability("平台收入概览", "..."),
        "listMyAppointments",        new PromptCapability("预约记录查询", "...")
    );

    /** 同步入口（chat 用） */
    public List<ToolCallback> getTools(UserRoleEnum role, Long userId) {
        return getTools(role, userId, SseEventSender.NOOP);
    }

    /** SSE 入口 */
    public List<ToolCallback> getTools(UserRoleEnum role, Long userId, SseEventSender sender) {
        return switch (role) {
            case TENANT   -> List.of(searchHouses(sender), getHouseDetail(sender),
                                     listMyAppointments(userId, role));
            case LANDLORD -> List.of(searchHouses(sender), getHouseDetail(sender),
                                     getIncomeOverview(userId), listMyAppointments(userId, role));
            case ADMIN    -> List.of(getPlatformIncomeOverview());
        };
    }

    /** Prompt 能力摘要（供 ToolCapabilityFormatter 使用，签名不变） */
    public List<PromptCapability> getPromptCapabilities(UserRoleEnum role, Long userId) {
        return getTools(role, userId, SseEventSender.NOOP).stream()
            .map(tc -> CAPABILITY_MAP.get(tc.getToolDefinition().name()))
            .filter(Objects::nonNull)
            .toList();
    }

    private ToolCallback searchHouses(SseEventSender sender) {
        return FunctionToolCallback.builder("searchHouses", (HouseSearchRequest req) -> {
                try {
                    HouseSearchRequest n = HouseSearchInputNormalizer.normalize(req);
                    HouseUserCursorQueryDTO dto = /* 不变 */ ;
                    List<HousePageVO> houses = houseService.pageForUserCursor(dto).getList();
                    if (houses == null || houses.isEmpty()) return "未找到符合条件的房源";

                    // 关键：for + break，逐条发卡片，断连即停
                    for (HousePageVO h : houses) {
                        if (!sender.card(toHouseCard(h))) {
                            log.debug("client disconnected, abort card emission");
                            break;
                        }
                    }
                    return houses.stream().map(HouseSearchResult::from).toList();
                } catch (Exception e) {
                    log.error("searchHouses error", e);
                    return "房源搜索暂时不可用";
                }
            })
            .description(/* 不变 */)
            .inputType(HouseSearchRequest.class)
            .build();
    }
    // 其余 tool 同理
}
```

**删除**：`ToolBundle` / `ToolRegistration`。
**保留**：`PromptCapability`（内部 record，对外 API 不变）。

### 4.6 `AiChatServiceImpl.chatStreamV2`

```java
@Override
public SseEmitter chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role) {
    SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
    String messageId = "m_" + System.currentTimeMillis();
    SseEventSender sender = new SseEventSender(emitter, objectMapper, messageId);

    emitter.onTimeout(() -> { sender.error("响应超时"); emitter.complete(); });
    emitter.onError(ex -> log.warn("SSE error, messageId={}", messageId, ex));

    aiTaskExecutor.execute(() ->
        runChatStream(question, sessionId, userId, role, sender, emitter, messageId));
    return emitter;
}

private void runChatStream(String question, String sessionId, Long userId, UserRoleEnum role,
                           SseEventSender sender, SseEmitter emitter, String messageId) {
    StringBuilder buf = new StringBuilder();
    try {
        String systemPrompt = promptAssembler.build(role, userId, DateUtil.now());
        List<ToolCallback> tools = aiToolProvider.getTools(role, userId, sender);

        chatClient.prompt()
            .system(s -> s.text(systemPrompt))
            .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
            .user(question)
            .toolCallbacks(tools.toArray(new ToolCallback[0]))
            .options(OpenAiChatOptions.builder()
                .model(defaultModel)
                .extraBody(Map.of("enable_thinking", false))
                .build())
            .stream().content()
            .takeUntil(chunk -> {
                boolean ok = sender.text(chunk);
                if (ok) buf.append(chunk);
                return !ok;       // 断连 → 取消上游订阅，尽早停止消费模型流
            })
            .blockLast();

        sender.done();
        emitter.complete();

        // 边缘任务 1：会话元信息
        Thread.ofVirtual().start(() -> touchSessionMeta(sessionId, question, buf.toString()));

        // 边缘任务 2：卡片持久化
        List<Object> cards = sender.emittedCards();
        if (!cards.isEmpty()) {
            Thread.ofVirtual().start(() -> {
                try { redisChatMemory.addMetadata(sessionId, "house_cards", cards); }
                catch (Exception e) { log.warn("persist cards failed", e); }
            });
        }
    } catch (Exception e) {
        log.error("AI stream failed, messageId={}", messageId, e);
        sender.error("AI 回复失败：" + e.getMessage());
        try { emitter.complete(); } catch (Exception ignore) {}
    }
}
```

**Reactor 出现位置**：仅 `.stream().content().takeUntil(...).blockLast()` 一行链式表达，业务代码全为同步思维。

### 4.7 `AiChatController` 简化

```java
@PostMapping(value = "/stream/v2", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter chatStreamV2(@RequestBody @Valid ChatDTO dto) {
    // 鉴权已由 SaInterceptorAsyncGuard 在 REQUEST 阶段完成
    Long userId = StpUtil.getLoginIdAsLong();
    UserRoleEnum role = UserContext.getRole();
    return aiChatService.chatStreamV2(
        dto.getQuestion(), userId + ":" + dto.getSessionId(), userId, role);
}
// 删除：chatStream（v1 端点）
```

### 4.8 `SaTokenConfig` 改造（关键）

```java
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptorAsyncGuard())
                .addPathPatterns("/**")
                .order(-100);
        // 移除：原 excludePathPatterns("/ai/stream", "/ai/stream/v2")
    }

    private static class SaInterceptorAsyncGuard implements HandlerInterceptor {
        private final SaInterceptor delegate = new SaInterceptor(handle -> {
            SaRouter.match("/**")
                    .notMatch(/* 现有白名单，去掉 /ai/stream*, /ai/stream/v2 */)
                    .check(r -> StpUtil.checkLogin());
            SaRouter.match("/admin/**")
                    .check(r -> StpUtil.checkRole("ADMIN"));
        });

        @Override
        public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler)
                throws Exception {
            // ① ASYNC dispatch 短路：**仅 SSE 端点**放行，其余非 SSE 的 ASYNC 继续走正常拦截器
            //   ⚠️ 注意：必须用 `&& isSseEndpoint(req)` 限定后才 return true。
            //   错误写法 `return isSseEndpoint(req);` 会在非 SSE ASYNC 时返回 false 直接阻塞请求，
            //   导致未来新增的 DeferredResult / Callable 端点 ASYNC dispatch 阶段被拒绝。
            if (req.getDispatcherType() == DispatcherType.ASYNC && isSseEndpoint(req)) {
                return true;
            }
            // 非 SSE ASYNC 与所有 REQUEST：fall through 到 delegate.preHandle 走正常鉴权

            try {
                return delegate.preHandle(req, res, handler);
            } catch (NotLoginException e) {
                if (isSseEndpoint(req)) {
                    // ② SSE 端点：返回真实 HTTP 401，前端 response.ok === false 走错误分支
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write(
                        "{\"code\":401,\"message\":\"未登录或登录已失效\"}");
                    res.getWriter().flush();
                    return false;
                }
                throw e; // 非 SSE：保持原约定（GlobalExceptionHandler → 200+code=401）
            }
        }

        /** 路径判断剥离 contextPath，兼容网关前缀 */
        private static boolean isSseEndpoint(HttpServletRequest req) {
            String path = req.getRequestURI();
            String ctx  = req.getContextPath();
            if (ctx != null && !ctx.isEmpty() && path.startsWith(ctx)) {
                path = path.substring(ctx.length());
            }
            return path.startsWith("/ai/stream");
        }
    }
}
```

**双守卫语义**：
- DispatcherType.ASYNC + SSE 路径 → 短路：避免 `SaHolder.getRequest()` 在异步线程上炸
- NotLoginException + SSE 路径 → 真 HTTP 401：避免前端把 200+code=401 当空流

### 4.9 删除清单

```
[x] AiChatController.chatStream                 (v1 端点)
[x] AiChatService.chatStream                    (接口方法)
[x] AiChatServiceImpl.chatStream                (实现)
[x] AiChatServiceImpl.buildEventJson            (被 SseEventSender 取代)
[x] AiToolProvider.ToolBundle                   (record，被 sender 取代)
[x] AiToolProvider.ToolRegistration             (record，过度抽象)
[x] AiToolProvider.getToolBundle()              (方法)
[x] AiStreamEventDTO.java                       (整文件，被 AiStreamEvent record 取代)

[保留]
[ ] AiToolProvider.PromptCapability             (内部 record，被 ToolCapabilityFormatter 使用)
[ ] AiToolProvider.getPromptCapabilities()      (签名不变)
[ ] AiChatService.chat / AiChatServiceImpl.chat (同步方法)
[ ] redisChatMemory.addMetadata 调用            (改到 done() 后异步，行为不变)
```

### 4.10 后端验收

```
[ ] /ai/stream/v2 + 合法 token → 流式输出正常
[ ] /ai/stream/v2 + 无 token   → HTTP 401 + JSON body（非 200+code=401）
[ ] /ai/stream/v2 + 过期 token → HTTP 401
[ ] LLM 流中途异常 → emit error 事件，emitter 关闭，前端立即收到错误
[ ] 客户端断连 → sender.text() 立即返回 false，takeUntil 取消订阅，尽早停止消费模型流
[ ] 多卡片 Tool 触发 → 卡片在 done 之前实时穿插出现，不再尾部批发
[ ] 连续 5 次问答 → SaInterceptor 在 REQUEST 正常工作，ASYNC 短路无报错
[ ] /ai/stream（v1 端点）→ 404
[ ] 历史卡片持久化 → done() 后异步写入 Redis，前端切换会话能还原
```

---

## 5. 前端详细设计

### 5.1 文件改动总览

| 文件 | 操作 | 关键变化 |
|---|---|---|
| `domain/types.ts` | 重写 | `AiPart[]` → `Segment[]`；事件类型 6 → 1；`data: unknown` |
| `domain/applyStreamEvent.ts` | 大幅简化 | ~250 行 → ~50 行 |
| `infra/sseClient.ts` | 改 | 终态判断 `evt.type` + `terminalSeen` + 401 解析 |
| `infra/markdown.ts` | 改 | `renderMarkdown` 集成 2KB threshold + `balanceFences` |
| `infra/aiRepository.ts` | 不变 | 历史响应字段 `cards` 不变 |
| `stores/useAiChatStore.ts` | 重构 | segments + backendMessageId + startAssistantStream |
| `components/AiChatShell.vue` | 改 1 处 | `streamingProgressKey` 从 parts 派生改 segments |
| `components/AiMessageList.vue` | 改 | `AiMessageWithParts` → `AiMessage`：line 10 import 类型、line 16 prop 类型、line 112 函数参数类型 |
| `components/AiMessageItem.vue` | 重写渲染分发 | segments 时间线 + actions 在 message 末尾 |
| `components/renderers/MarkdownPart.vue` | 改 prop | `part: MarkdownTextPart` → `segment: TextSegment`（保留文件名） |
| `components/renderers/HouseCardPart.vue` | 改 prop | 同上（保留文件名） |
| `components/renderers/ErrorSegment.vue` | 新建 | 错误段渲染 |
| `components/renderers/UnknownPart.vue` | 删 | 不再需要 fallback |
| `components/renderers/ActionButtonsPart.vue` | 删 | 协议未保留 |
| `components/renderers/CitationListPart.vue` | 删 | 协议未保留 |
| `components/index.ts` | 改 | 移除已删除组件 export |
| `h5/src/modules/ai/index.ts` | 改 | 移除已删除类型/工具/组件 export |
| `h5/src/utils/auth.js` | 改 | 在现有文件中**追加** `notifyAuthInvalid(message?)` 公共函数（清理 user/message store + clearAuth + showToast + router.replace），供 axios 与 SSE store 共用。**不**新建 `auth.ts`，避免与现有 `@/utils/auth` 解析冲突 |
| `h5/src/utils/request.js` | 改 | `handleAuthInvalid` 内部清理逻辑替换为调用 `notifyAuthInvalid()`（保留前置的 token snapshot 比较） |

### 5.2 `types.ts`

```ts
export type StreamPhase =
  | 'idle' | 'session_preparing' | 'history_loading'
  | 'sending' | 'streaming' | 'done' | 'error' | 'cancelled'

export type Segment =
  | { kind: 'text';  content: string; html: string }
  | { kind: 'card';  data: HouseCardData }
  | { kind: 'error'; message: string }

export interface HouseCardData {
  houseId: string | number
  title: string
  coverUrl?: string
  district?: string
  roomType?: string
  area?: number | string
  monthlyRent?: number | string
}

export type MessageStatus = 'pending' | 'streaming' | 'done' | 'error'
export type MessageRole = 'user' | 'ai'

export interface AiMessage {
  id: string                    // 稳定本地 ID，整个生命周期不变
  backendMessageId?: string     // 后端首事件返回，仅记录，不参与 UI 寻址
  sessionId: string
  role: MessageRole
  status: MessageStatus
  ts: number
  segments: Segment[]
  content?: string              // 仅 user 消息使用
}

export interface AiStreamEvent {
  messageId: string
  type: 'text' | 'card' | 'error' | 'done'
  data: unknown
  ts?: number
}
```

### 5.3 `applyStreamEvent.ts`

```ts
import { renderMarkdown } from '../infra/markdown'
import type { AiMessage, AiStreamEvent, Segment, HouseCardData } from './types'

export function applyStreamEvent(msg: AiMessage, event: AiStreamEvent): void {
  switch (event.type) {
    case 'text': {
      const chunk = String(event.data ?? '')
      const last = msg.segments[msg.segments.length - 1]
      if (last?.kind === 'text') {
        last.content += chunk
        last.html = renderMarkdown(last.content)
      } else {
        msg.segments.push({ kind: 'text', content: chunk, html: renderMarkdown(chunk) })
      }
      return
    }
    case 'card':
      msg.segments.push({ kind: 'card', data: event.data as HouseCardData })
      return
    case 'error':
      msg.segments.push({ kind: 'error', message: String(event.data ?? 'AI 返回异常') })
      msg.status = 'error'
      return
    case 'done':
      msg.status = 'done'
      return
  }
}

export function createEmptyAiMessage(id: string, sessionId: string): AiMessage {
  return { id, sessionId, role: 'ai', status: 'streaming', ts: Date.now(), segments: [] }
}

export function generateId(prefix = ''): string {
  const ts = Date.now().toString(36)
  const rnd = Math.random().toString(36).slice(2, 8)
  return prefix ? `${prefix}_${ts}_${rnd}` : `${ts}_${rnd}`
}
```

### 5.4 `markdown.ts`

```ts
const LARGE_TEXT_THRESHOLD = 2048

export function balanceFences(md: string): string {
  const count = (md.match(/```/g) || []).length
  return count % 2 === 1 ? md + '\n```' : md
}

export function renderMarkdown(md: string): string {
  if (!md) return ''
  if (md.length > LARGE_TEXT_THRESHOLD) return escapeHtml(md)
  try {
    const balanced = balanceFences(md)
    const raw = marked.parse(balanced)
    return DOMPurify.sanitize(typeof raw === 'string' ? raw : '', DOMPURIFY_CONFIG) as string
  } catch (e) {
    console.error('Markdown parse error:', e)
    return escapeHtml(md)
  }
}

export const safeMarkdownToHtml = renderMarkdown   // 向后兼容 alias
```

### 5.5 `sseClient.ts` 关键改动

```ts
const TERMINAL_TYPES = new Set(['done', 'error'])
let terminalSeen = false

// 401 解析
if (!response.ok) {
  let errorMsg = `HTTP ${response.status}`
  try {
    const body = await response.json()
    if (body?.message) errorMsg = body.message
  } catch { /* 非 JSON */ }
  const error = new Error(errorMsg)
  error.name = response.status === 401 ? 'UnauthorizedError' : 'HttpError'
  throw error
}

// 事件循环内：
const evt = JSON.parse(content) as AiStreamEvent
onEvent(evt, version)
if (TERMINAL_TYPES.has(evt.type)) {
  terminalSeen = true
  isConnected = false
  onDone(version)
  return
}

// reader EOF 兜底：
if (done) {
  if (!terminalSeen) { isConnected = false; onDone(version) }
  return
}
```

### 5.6 `useAiChatStore.ts` 核心改动

```ts
// 状态：删除 partMap、enrichMessage；保留 messageMap（内嵌 segments）

const activeMessages = computed<AiMessage[]>(() => {
    const sid = activeSessionId.value
    if (!sid) return []
    return (messageOrderBySession[sid] || [])
        .map(id => messageMap[id])
        .filter(Boolean)
})

/** 内部：仅启动 AI 流式（不创建 user 消息） */
async function startAssistantStream(sessionId: string, question: string): Promise<string> {
    const aiMsgId = generateId('m')
    messageMap[aiMsgId] = {
        id: aiMsgId, sessionId, role: 'ai',
        status: 'streaming', ts: Date.now(), segments: []
    }
    appendMessageToSession(sessionId, aiMsgId)

    streamState.phase = 'sending'
    streamState.messageId = aiMsgId
    streamState.error = null
    streamState.sessionId = sessionId

    const controller = sseClient.connect('/ai/stream/v2', { question, sessionId }, {
        onEvent: (e, v) => {
            if (!sseClient.isCurrent(v)) return
            const msg = messageMap[aiMsgId]
            if (!msg) return
            if (!msg.backendMessageId && e.messageId) msg.backendMessageId = e.messageId
            applyStreamEvent(msg, e)
        },
        onDone: (v) => sseClient.isCurrent(v) && handleStreamDone(sessionId, aiMsgId),
        onError: (e, v) => sseClient.isCurrent(v) && handleStreamError(sessionId, aiMsgId, e)
    })
    // ★ 必须持有 AbortController，否则 cancelStreaming() / 切会话失效
    //   （与现状 useAiChatStore.ts:432 一致）
    streamState.abortController = controller
    streamState.phase = 'streaming'
    return aiMsgId
}

async function sendQuestion(question: string) {
    if (!canSend.value) return null
    const trimmed = question.trim()
    if (!trimmed) return null
    const sessionId = await ensureSession()

    const userMsgId = generateId('u')
    messageMap[userMsgId] = {
        id: userMsgId, sessionId, role: 'user',
        status: 'done', ts: Date.now(), segments: [], content: trimmed
    }
    appendMessageToSession(sessionId, userMsgId)
    patchSessionPreview(sessionId, trimmed)

    const aiMsgId = await startAssistantStream(sessionId, trimmed)
    return { userMsgId, aiMsgId }
}

async function regenerate(messageId: string): Promise<void> {
    const msg = messageMap[messageId]
    if (!msg || msg.role !== 'ai') return
    const sessionId = msg.sessionId
    const ids = messageOrderBySession[sessionId] || []
    const idx = ids.indexOf(messageId)
    if (idx <= 0) return
    const userMsg = messageMap[ids[idx - 1]]
    if (!userMsg || userMsg.role !== 'user' || !userMsg.content) return

    delete messageMap[messageId]
    ids.splice(idx, 1)
    await startAssistantStream(sessionId, userMsg.content)
}

function handleStreamDone(_sessionId: string, messageId: string): void {
    const msg = messageMap[messageId]
    if (msg && msg.status === 'streaming') msg.status = 'done'   // 防覆盖 error
    streamState.phase = msg?.status === 'error' ? 'error' : 'done'
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null
    fetchSessions(true)
}

function handleStreamError(_sessionId: string, messageId: string, error: Error): void {
    const msg = messageMap[messageId]
    if (msg) {
        msg.status = 'error'
        const text = error.name === 'UnauthorizedError'
            ? '登录已失效，请重新登录'
            : (error.message || '网络错误')
        msg.segments.push({ kind: 'error', message: text })
    }
    streamState.phase = 'error'
    streamState.error = error.message
    if (error.name === 'UnauthorizedError') {
        // ★ 复用与 axios 拦截器一致的清理 + 跳转逻辑
        //   参考 h5/src/utils/request.js:75 handleAuthInvalid 实现：
        //     userStore.token = ''；userStore.userInfo = {}；
        //     messageStore.clear()；clearAuth()；
        //     showToast('登录已过期，请重新登录')；
        //     router.replace('/login?redirect=' + encodeURIComponent(currentPath))
        //
        //   实施建议（**纳入本次重构**）：
        //   在现有 h5/src/utils/auth.js 中**追加** notifyAuthInvalid(message?) 公共函数，
        //   request.js 与 useAiChatStore.ts 都调用该函数，避免重复实现。
        //   ⚠️ 不新建 auth.ts：项目当前只有 auth.js，新建同名 .ts 会与现有 `@/utils/auth` 路径解析冲突。
        //   SSE 场景无需 axios 那套 tokenSnapshot 比较（fetch 没有重试场景），
        //   直接调用 notifyAuthInvalid() 即可。
        notifyAuthInvalid(error.message)
    }
}
```

### 5.7 `AiChatShell.vue` `streamingProgressKey` 改造

```ts
// line 77-94 区域
const segKey = message.segments.map((seg) => {
    if (seg.kind === 'text')  return `t:${seg.content.length}`
    if (seg.kind === 'card')  return `c:${(seg.data as any).houseId ?? ''}`
    if (seg.kind === 'error') return `e:${seg.message.length}`
    return 'u'
}).join('|')
return `${message.id}:${message.status}:${message.segments.length}:${segKey}`
```

### 5.8 `AiMessageItem.vue` 渲染层

```vue
<template>
    <div :class="['ai-message-item', message.role]">
        <!-- 头像、waiting state 保留 -->
        <div v-if="message.role === 'ai'" class="message-content-wrapper">
            <template v-for="(group, gi) in groupedSegments" :key="gi">
                <div v-if="group.kind === 'carousel'" class="house-carousel">
                    <div class="carousel-track">
                        <HouseCardPart v-for="(s, i) in group.segments" :key="i" :segment="s" />
                    </div>
                </div>
                <template v-else>
                    <MarkdownPart v-if="group.segments[0].kind === 'text'" :segment="group.segments[0]" />
                    <ErrorSegment v-else-if="group.segments[0].kind === 'error'" :segment="group.segments[0]" />
                </template>
            </template>

            <!-- ★ message 级 actions：不绑定到任何 segment 末尾 -->
            <div v-if="showActions" class="message-actions">
                <button class="message-action-btn" @click="copyMessage">复制</button>
                <button class="message-action-btn" @click="handleRegenerate">重新生成</button>
            </div>
        </div>
        <div v-else class="message-bubble user-bubble">{{ message.content }}</div>
    </div>
</template>
```

复制逻辑只拼接 text segments：

```ts
async function copyMessage() {
    const text = props.message.segments
        .filter(s => s.kind === 'text')
        .map(s => (s as Extract<Segment, { kind: 'text' }>).content)
        .join('\n')
    if (!text) return
    try { await navigator.clipboard.writeText(text) } catch { /* fallback */ }
}
```

### 5.9 历史消息加载（aiRepository → store）

后端 `AiSessionServiceImpl.parseMessages` 不变（仍返回 `cards: List<Map>` 字段）；前端 `fetchRecentHistory` 转 segments：

```ts
if (role === 'user') {
    messageMap[msgId] = {
        id: msgId, sessionId, role: 'user', status: 'done',
        ts: timestamp, segments: [], content: item.content || ''
    }
} else {
    const segments: Segment[] = []
    if (item.content) {
        segments.push({
            kind: 'text', content: item.content, html: renderMarkdown(item.content)
        })
    }
    if (item.cards?.length) {
        item.cards.forEach((card: HouseCardData) =>
            segments.push({ kind: 'card', data: card }))
    }
    messageMap[msgId] = {
        id: msgId, sessionId, role: 'ai', status: 'done',
        ts: timestamp, segments
    }
}
```

历史卡片始终在文本之后（与持久化时点一致），与流式实时交错效果不同但符合"历史"语义。

### 5.10 模块出口清理

**`components/index.ts`**：

```ts
export { default as AiChatShell }    from './AiChatShell.vue'
export { default as AiChatHeader }   from './AiChatHeader.vue'
export { default as AiMessageList }  from './AiMessageList.vue'
export { default as AiMessageItem }  from './AiMessageItem.vue'
export { default as AiComposer }     from './AiComposer.vue'
export { default as AiSessionDrawer }from './AiSessionDrawer.vue'
export { default as AiWelcomeScreen }from './AiWelcomeScreen.vue'
export { default as AiScrollToBottom}from './AiScrollToBottom.vue'

export { default as MarkdownPart }   from './renderers/MarkdownPart.vue'
export { default as HouseCardPart }  from './renderers/HouseCardPart.vue'
export { default as ErrorSegment }   from './renderers/ErrorSegment.vue'
// 删除 ActionButtonsPart / CitationListPart / UnknownPart
```

**`h5/src/modules/ai/index.ts`** 修剪范围：

```
删除导出：
  AiMessageWithParts, AiPartType, AiPart,
  MarkdownTextPart, HouseCardPart, ActionButtonsPart, CitationListPart, ErrorNoticePart,
  createEmptyPart, mergePartData,
  ActionButtonsPartComponent, CitationListPartComponent, UnknownPart,
  createMarkdownPipeline, MarkdownPipeline (转为内部使用)

新增导出：
  type Segment, HouseCardData, AiStreamEvent
  renderMarkdown, balanceFences, escapeHtml
  ErrorSegment 组件
```

### 5.11 前端验收

```
[ ] 流式输出 → 文字逐 chunk 增长，卡片到达瞬间渲染
[ ] LLM 写代码块流式过程 → 不闪烁（balanceFences 兜底）
[ ] 大于 2KB 的文本 → 降级为转义纯文本，不影响渲染性能
[ ] HTTP 401 → 提示"登录已失效，请重新登录"，触发跳转登录页
[ ] HTTP 5xx / 网络中断 → 错误 segment 显示
[ ] error 事件后 reader EOF → status 保持 'error'，不被 done 覆盖
[ ] 历史消息切换会话 → 文字 + 卡片正常还原（cards 字段映射 segments）
[ ] 重新生成 → 旧 AI 消息删除，新 AI 流式启动；不重复创建用户消息
[ ] 切换会话/取消流式 → 占位消息正确清理（稳定本地 ID 不重挂载）
[ ] 多卡片 → 横滑 carousel 工作正常
[ ] 复制按钮 → 正确拼接所有 text segment 内容（跳过 card / error）
[ ] 操作按钮 → 在所有 segment 之后展示，无论最后段是 text 还是 carousel
```

---

## 6. 风险与执行顺序

### 6.1 实施 Phase 划分

```
Phase 0  环境验证（不动业务代码）
   ├─ JDK 21 本地安装 + IDEA SDK 切换
   ├─ pom.xml 改 java.version；建议 <source>/<target> 改 <release>${java.version}</release>
   ├─ Dockerfile 两处 17 → 21
   ├─ mvn -q -DskipTests compile（必须通过）
   ├─ mvn test（必须通过，作为基线）
   ├─ docker build -f backend/Dockerfile .（必须通过）
   └─ 全量启动 + Smoke：登录、房源列表、当前 /ai/stream/v2 走得通
   产出：JDK 21 兼容性报告
   回滚：还原 pom + Dockerfile

Phase 1  后端基础设施（先建抽象，不动调用方）
   ├─ 新建 stream/SseEventSender.java + 单测
   ├─ 新建 dto/AiStreamEvent.java（与现有 DTO 共存）
   ├─ AiConfig.java 增加 aiTaskExecutor Bean
   └─ mvn test
   提交粒度：1 个原子 commit
   产出：基础设施就绪
   回滚：删 3 个新文件

Phase 2  后端核心切换（拆 3 个原子提交）
   2a backend-infra（重构 AiToolProvider）
      - PromptCapability 内部 record + CAPABILITY_MAP
      - getTools 双入口 + 删 ToolBundle / ToolRegistration
   2b backend-stream-switch（核心切换）
      - AiChatService 接口改返回类型 + 删 chatStream(v1)
      - AiChatServiceImpl 重写 chatStreamV2 + 删 v1 + 删 buildEventJson
      - AiChatController 删 v1 端点 + 删手动 checkLogin
      - 删 AiStreamEventDTO.java
   2c satoken-guard（鉴权统一）
      - SaTokenConfig 包 SaInterceptorAsyncGuard
      - 移除 v1/v2 排除项
      - 验证 ASYNC + 401 两条路径
   产出：后端可独立联调（前端会因 JSON 解析错误而临时失败，正常）
   回滚：git revert 任意子 commit

Phase 3  前端核心切换（拆 3 个原子提交）
   3a frontend-domain-store
      - types.ts 重写 + applyStreamEvent.ts 简化
      - markdown.ts 增 balanceFences + 2KB threshold
      - sseClient.ts 加 terminalSeen + 401 解析
      - useAiChatStore.ts 重构（segments / startAssistantStream / regenerate）
   3b frontend-renderers
      - AiMessageItem.vue 重写 + 新建 ErrorSegment.vue
      - MarkdownPart.vue / HouseCardPart.vue 改 prop
      - AiChatShell.vue streamingProgressKey 改 segments
      - 删 UnknownPart / ActionButtonsPart / CitationListPart
   3c frontend-exports-cleanup
      - components/index.ts 修剪
      - h5/src/modules/ai/index.ts 修剪
   产出：前后端通路打通
   回滚：git revert 任意子 commit

Phase 4  联调与验收
   ├─ 跑后端验收（§4.10）+ 前端验收（§5.11）
   ├─ 性能验证：流式平滑度、卡片实时性
   ├─ 异常路径：断 token、断网、Tool 异常
   └─ 修复发现的边界 bug
```

### 6.2 风险登记册

| # | 风险 | 概率 | 影响 | 缓解 |
|---|---|---|---|---|
| R1 | JDK 21 + Spring Boot 3.4 + Spring AI 1.1.2 兼容性 | 中 | 高 | Phase 0 提前验证 mvn compile / test / docker build；如 incompat 暂回退 17 |
| R2 | `SaInterceptorAsyncGuard` 实际行为与设想不符 | 中 | 高 | Phase 2c 单 endpoint curl 测试；兜底：保留 excludePathPatterns + Controller 鉴权 |
| R3 | `ChatClient.stream().blockLast()` 在虚拟线程上反应式调度 hang | 低 | 高 | Phase 2 单测覆盖；如阻塞改用 `.toIterable()` |
| R4 | sender.synchronized 与主线程串行写入 emitter 死锁 | 低 | 中 | sender 同步块短小，预测无锁竞争 |
| R5 | `takeUntil` 取消上游订阅但 OpenAI HTTP 仍跑（继续计费） | 中 | 低 | 接受现状（验收文案已降级），后期可探索 ChatClient cancel 机制 |
| R6 | 历史卡片异步持久化 race（done 后立即切换会话查询历史） | 低 | 低 | redisChatMemory.addMetadata 同步写 Redis，毫秒级 |
| R7 | 前端 `streamingProgressKey` 重计算频率高导致虚拟列表卡顿 | 低 | 低 | segments 数量远小于 parts；预期更快 |
| R8 | DispatcherType=ASYNC 短路误伤其他 async 端点 | **极低**（已验证） | 中 | **已 grep 验证**：除 AI Flux 端点外无其他 SseEmitter / DeferredResult / Callable / WebAsyncTask / StreamingResponseBody；`BrowsingHistoryRecordService.@Async` 不属于 Servlet async dispatch。**且方案已限定到 SSE 路径**：`if (DispatcherType.ASYNC && isSseEndpoint(req)) return true;`，未来新增非 SSE async 端点不会被误绕过。 |

### 6.3 强顺序与可并行

```
强顺序：Phase 0 → 1 → 2 → 3 → 4（前序未通不进下一阶段）
Phase 2 内部子任务：必须按 2a → 2b → 2c
Phase 3 内部子任务：必须按 3a → 3b → 3c
Phase 2 与 Phase 3 不能并行（协议不一致直接破联调）
```

### 6.4 回滚策略

每个原子 commit 独立 revertable；建议工作分支：`feat/ai-sse-emitter-refactor`，最终 squash-merge。

### 6.5 时间估算

| Phase | 工作量 | 备注 |
|---|---|---|
| 0 | 0.5 天 | 含依赖验证 |
| 1 | 0.5 天 | 含单测 |
| 2 | 1 天 | 重头戏（拆 3 个 commit） |
| 3 | 1 天 | 重头戏（拆 3 个 commit） |
| 4 | 0.5-1 天 | 取决于 bug 数 |
| 合计 | **3.5-4 天** | 单人专注 |

---

## 7. 论文加分点（可选）

### 7.1 流式协议精简（4-状态 SSE 模型）

> 本系统在 SSE 流式协议设计上摒弃多层级事件嵌套（如 `message.*` 与 `part.*` 双层划分），收敛为单一事件结构 `{messageId, type, data, ts}`，通过 `type` 字段判别 `text / card / error / done` 四种语义。前端流事件归约器分支数从 6 减至 4，状态机层级单一、可读性显著提升。

### 7.2 Tool Calling 副作用解耦（事件发射器抽象）

> 在 Spring AI Tool Calling 链路中，本系统通过 `SseEventSender` 抽象层将工具执行结果以事件流形式注入主响应通道，替代原"工具闭包写入共享 List + 流结束后批量补发"的二段式实现。结构化卡片可在大模型仍在生成文本时即时呈现给用户，端到端首屏可见时间从 LLM 完成时点提前到 Tool 执行完成时点。`SseEventSender` 同时承担序列化、并发互斥、断连吞掉、卡片缓冲、终态原子化五项职责，工具实现层无需感知 SseEmitter 存在。

### 7.3 Java 21 虚拟线程 + Reactor 边界收敛

> 系统将 Spring AI 的 Reactor `Flux` 限制在 `.stream().content().takeUntil(...).blockLast()` 单一表达式内，外层用 Java 21 虚拟线程承载阻塞调用与事件分发；通过 `takeUntil` 实现客户端断连时尽早取消上游订阅。鉴权层引入 `DispatcherType + SSE 路径双守卫` 拦截器包装，解决 `SaHolder.getRequest()` 在异步 dispatch 阶段失效问题，将所有鉴权统一在 Sa-Token 拦截器层完成，消除 Controller 内手动 `checkLogin` 的工程债务。

### 7.4 流式 Markdown 渲染稳定性策略

> 针对流式渲染过程中 Markdown 代码块围栏（fenced code block）尚未闭合导致的解析抖动问题，本系统在 `renderMarkdown` 入口加入"未闭合围栏自动补齐"策略；结合 2KB 大文本降级（转义纯文本）和 DOMPurify 白名单 XSS 防护，实现流式过程零闪跳、低延迟、抗 XSS 三重保障。

---

## 8. 附录

### 8.1 不变更项一览（避免误改）

- `RedisChatMemory` 接口与实现
- `AiSessionService` / `AiSessionServiceImpl`（含 `parseMessages` 历史卡片解析）
- `PromptAssembler` / `PromptTemplateLoader` / `PromptContext`
- `ToolCapabilityFormatter`
- `HouseSearchInputNormalizer`
- 全部 Tool 业务实现（`HouseService.pageForUserCursor` 等）
- 前端 `aiRepository.ts` API 调用
- 前端 `composables/useAiScroll.ts` / `useViewportKeyboard.ts`
- 前端历史消息 `cards` 字段语义

### 8.2 后续可探索方向（非本次范围）

- ChatClient 取消机制：客户端断连时主动 cancel OpenAI HTTP 请求
- 流式渲染 segment 级 debounce/pipeline（仅在演示卡顿时启用）
- 全 Tomcat 虚拟线程化（`spring.threads.virtual.enabled=true`）
- `<release>${java.version}</release>` 替代 `<source>/<target>` 模式（更符合 JDK 21 编译约束）
- README.md 中 "Java 17" 字样同步更新

---

**文档结束**
