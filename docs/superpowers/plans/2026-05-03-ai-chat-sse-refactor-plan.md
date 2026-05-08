# AI Chat SSE + Virtual Threads Refactor — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 AI 聊天模块从 `Flux<String>` 迁移到 `SseEmitter` + Java 21 虚拟线程；SSE 协议从 6 种事件简化为单一事件 `{messageId, type, data, ts}`；Tool 卡片实时交错出现；Sa-Token 鉴权统一处理；删除 v1 死代码。

**Architecture:** Servlet 线程负责鉴权 + 构造 emitter；虚拟线程承载 LLM 流消费 + 事件分发；Reactor 仅出现在 `chatClient.stream()...takeUntil().blockLast()` 一行；前端用 segments 时间线模型替代 parts 聚合模型。

**Tech Stack:** Java 21 (升级自 17), Spring Boot 3.4.0, Spring AI 1.1.2, Sa-Token, MyBatis-Plus, Vue 3 + TypeScript, marked, DOMPurify, Vite, npm。

**Spec reference:** `docs/superpowers/specs/2026-05-03-ai-chat-sse-refactor-design.md`（1095 行；含完整代码样例与 22 处补丁登记；后续步骤会反复引用）。

**Branch:** 建议在 `feature/ai-sse-emitter-refactor` 工作分支上推进。所有 commit 走原子提交，最终 squash-merge。

**Verification:** 后端用 JUnit 5（spring-boot-starter-test 已在 pom）+ curl + 启动联调；前端无单测框架，采用浏览器手动验收。

**Status (last updated 2026-05-05):**
- ✅ Phase 0 — JDK 17 → 21 (commit `63f41cc`)
- ✅ Phase 1 — Backend SSE infrastructure (commit `3a7ae67`)
- ✅ Phase 2 — SSE switch + virtual threads (Phase 2a + 2b combined; commit `ea0f713`)
- ✅ Phase 2c — Sa-Token guard (real HTTP 401 + ASYNC dispatch handling; commit `fa83984`)
- ✅ Phase 3a — Frontend Domain + Store (commit `6cdc573`)
- ✅ Phase 3b — Frontend Renderers (commit `1e3702e`)
- ✅ Phase 3c — Frontend Exports Cleanup (commit `034ce1e`)
- ⏸ Phase 4 — pending (end-to-end acceptance)

---

## Phase 0: Environment Verification (1 commit) ✅ COMPLETED — commit `63f41cc`

**目标：** 升 JDK 17 → 21，验证依赖兼容；建立测试基线。

### Task 0.1: 切换工作分支

**Files:**
- N/A（git 操作）

- [ ] **Step 1: 创建并切换到工作分支**

```bash
git status   # 确认工作目录干净（spec commit 已落地）
git checkout -b feature/ai-sse-emitter-refactor
git log --oneline -1
```

Expected: 当前分支 `feature/ai-sse-emitter-refactor`，HEAD 指向 spec commit。

---

### Task 0.2: 本地安装 JDK 21 + 配置 IDEA

**Files:**
- N/A（环境配置）

- [ ] **Step 1: 安装 JDK 21**

下载 Eclipse Temurin 21（推荐与 Dockerfile 镜像一致）：
- Windows: https://adoptium.net/temurin/releases/?version=21
- 或用 SDKMAN（Linux/Mac/WSL）: `sdk install java 21.0.5-tem`

验证：

```bash
java -version
# 期望输出包含 "21.x.x"
```

- [ ] **Step 2: IDEA 切换 Project SDK**

`File → Project Structure → Project → SDK` 选择 21。
`Project Structure → Modules → Sources → Language Level` 切到 `21`。

- [ ] **Step 3: 验证 Maven 用 JDK 21**

```bash
cd backend
./mvnw -version    # Linux/Mac/WSL
# 或 Windows: .\mvnw.cmd -version
```

Expected: 输出含 "Java version: 21".

---

### Task 0.3: 修改 pom.xml java.version

**Files:**
- Modify: `backend/pom.xml`

- [ ] **Step 1: 找到当前 java.version 配置**

Run: `grep -n "<java.version>" backend/pom.xml`

Expected: 显示 `<java.version>17</java.version>`。

- [ ] **Step 2: 改为 21；同时建议 `<source>/<target>` 改为 `<release>`**

把：
```xml
<java.version>17</java.version>
```
改成：
```xml
<java.version>21</java.version>
```

并把 maven-compiler-plugin 的 `<source>${java.version}</source><target>${java.version}</target>`（如有）改为：
```xml
<release>${java.version}</release>
```

如果 pom.xml 没有显式 maven-compiler-plugin 配置（继承自 spring-boot-starter-parent），不改。

- [ ] **Step 3: 验证编译**

```bash
cd backend
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。如出现错误（依赖与 JDK 21 不兼容），停下记录错误信息，回到 Phase 0 兼容性评估。

---

### Task 0.4: 修改 Dockerfile

**Files:**
- Modify: `backend/Dockerfile`

- [ ] **Step 1: 改 build stage**

把 `backend/Dockerfile:1`：
```dockerfile
FROM maven:3.9.6-eclipse-temurin-17 AS build
```
改成：
```dockerfile
FROM maven:3.9.6-eclipse-temurin-21 AS build
```

- [ ] **Step 2: 改 runtime stage**

把 `backend/Dockerfile:9`：
```dockerfile
FROM eclipse-temurin:17-jre
```
改成：
```dockerfile
FROM eclipse-temurin:21-jre
```

- [ ] **Step 3: 验证 Docker build**

```bash
docker build -f backend/Dockerfile -t rent-house-backend:jdk21-test .
```

Expected: BUILD SUCCESS。如失败（如 maven 镜像不存在），改用其他可用 tag（如 `maven:3.9.9-eclipse-temurin-21`），同步验证。

---

### Task 0.5: 跑测试基线

**Files:**
- N/A（验证）

- [ ] **Step 1: 跑现有测试**

```bash
cd backend
./mvnw test
```

Expected: 全部通过（如有失败，记录失败用例数；这是后续重构时的基线，**重构后失败数应不变多**）。

- [ ] **Step 2: 启动后端 smoke test**

```bash
./mvnw spring-boot:run
# 或 IDEA 直接跑 Application 主类
```

Expected: 启动成功，看到 "Started Application in X.X seconds"。

- [ ] **Step 3: smoke 测试当前 v2 SSE 端点（基线对照）**

用浏览器登录 H5 前端，发一条 AI 聊天消息，确认：
- 文字流式输出正常
- 房源卡片在文字结束后出现
- 切会话/取消功能正常

记录这个基线行为，重构后用作回归对照。

- [ ] **Step 4: 关闭后端**

```
Ctrl+C
```

---

### Task 0.6: 提交 Phase 0

**Files:**
- Modified: `backend/pom.xml`, `backend/Dockerfile`

- [ ] **Step 1: 检查改动**

```bash
git diff backend/pom.xml backend/Dockerfile
```

Expected: 仅 java.version 17→21 + Dockerfile 两处 17→21（如果改了 release，多一个改动）。

- [ ] **Step 2: 提交**

```bash
git add backend/pom.xml backend/Dockerfile
git commit -m "$(cat <<'EOF'
build(backend): upgrade JDK 17 → 21

- pom.xml: java.version 17 → 21
- Dockerfile: temurin-17 → temurin-21 (build + runtime stages)
- Verified: mvn -DskipTests compile, mvn test, docker build all pass
- Smoke tested current /ai/stream/v2 functionality as baseline
EOF
)"
```

- [ ] **Step 3: 验证 commit**

```bash
git log --oneline -1
```

Expected: 显示 build(backend) 提交。

**Rollback if needed:** `git revert HEAD`，还原 JDK 17 状态。

---

## Phase 1: Backend Infrastructure (1 commit) ✅ COMPLETED — commit `3a7ae67`

**目标：** 建抽象层（DTO + SseEventSender + virtual thread Bean），不动调用方。

### Task 1.1: 新建 AiStreamEvent record

**Files:**
- Create: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/dto/AiStreamEvent.java`

- [ ] **Step 1: 创建文件**

写入：
```java
package com.snowvictor.renthousebackend.modules.ai.dto;

/**
 * AI 流式事件（重构后单一协议）
 * <p>
 * 每条 SSE 事件均为 JSON 序列化的此 record，type 字段判别语义。
 * </p>
 *
 * @param messageId 服务端生成的消息 ID（同一对话流共享）
 * @param type      事件类型：text | card | error | done
 * @param data      事件载荷（text=String, card=Map, error=String, done=null）
 * @param ts        服务端时间戳（毫秒）
 */
public record AiStreamEvent(
        String messageId,
        String type,
        Object data,
        Long ts
) {}
```

- [ ] **Step 2: 验证编译**

```bash
cd backend
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。

---

### Task 1.2: 新建 SseEventSender + 单元测试

**Files:**
- Create: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSender.java`
- Create: `backend/src/test/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSenderTest.java`

- [ ] **Step 1: 写失败的单测**

创建 `SseEventSenderTest.java`：
```java
package com.snowvictor.renthousebackend.modules.ai.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SseEventSenderTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void textReturnsFalseAfterClientDisconnect() throws Exception {
        AtomicInteger sent = new AtomicInteger(0);
        SseEmitter emitter = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) throws IOException {
                sent.incrementAndGet();
                throw new IOException("client disconnected");
            }
        };
        SseEventSender sender = new SseEventSender(emitter, mapper, "m_test");

        boolean firstResult = sender.text("hello");
        boolean secondResult = sender.text("world");

        assertFalse(firstResult, "First send fails IOException → should return false");
        assertTrue(sender.isClosed(), "After IOException sender should be closed");
        assertFalse(secondResult, "Second send when closed → should return false");
        assertEquals(1, sent.get(), "Second send should not be attempted after close");
    }

    @Test
    void cardOnlyAddsToHistoryAfterSuccessfulSend() throws Exception {
        AtomicInteger sent = new AtomicInteger(0);
        SseEmitter emitter = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) throws IOException {
                sent.incrementAndGet();
                if (sent.get() > 1) throw new IOException("disconnect on second");
            }
        };
        SseEventSender sender = new SseEventSender(emitter, mapper, "m_test");

        sender.card(Map.of("houseId", 1));   // success → recorded
        sender.card(Map.of("houseId", 2));   // fails → NOT recorded

        assertEquals(1, sender.emittedCards().size(), "Only successfully sent card should be in history");
        assertEquals(1, ((Map<?, ?>) sender.emittedCards().get(0)).get("houseId"));
    }

    @Test
    void noopAcceptsAllOperations() {
        SseEventSender noop = SseEventSender.NOOP;
        assertTrue(noop.text("anything"));
        assertTrue(noop.card(Map.of()));
        assertFalse(noop.isClosed());
        assertEquals(0, noop.emittedCards().size());
        // error / done should not throw
        noop.error("ignored");
        noop.done();
    }

    @Test
    void terminalEventClosesSender() throws Exception {
        SseEmitter emitter = new SseEmitter() {
            @Override public void send(SseEventBuilder b) throws IOException {}
        };
        SseEventSender sender = new SseEventSender(emitter, mapper, "m_test");
        sender.done();
        assertTrue(sender.isClosed());
        assertFalse(sender.text("post-done text"), "text after done() should be no-op");
    }
}
```

- [ ] **Step 2: 跑测试，确认失败**

```bash
cd backend
./mvnw test -Dtest=SseEventSenderTest
```

Expected: COMPILATION FAILURE（SseEventSender 类还不存在）。

- [ ] **Step 3: 创建 SseEventSender 实现**

创建 `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSender.java`：

```java
package com.snowvictor.renthousebackend.modules.ai.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.dto.AiStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * SSE 事件发送抽象层
 * <p>
 * 职责边界：序列化 AiStreamEvent、并发互斥发送、客户端断连吞掉、
 * 卡片缓冲（供历史持久化）、终态原子化（done/error 后拒绝后续 send）。
 * </p>
 * <p>
 * 线程安全：send 全部 synchronized；emittedCards 修改也在 synchronized 内。
 * </p>
 */
@Slf4j
public class SseEventSender {

    /** 同步场景占位实例（chat 用，不持有 emitter） */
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

    /** @return false 表示流已关闭（断连或终态后），调用方应短路 */
    public boolean text(String chunk) { return send("text", chunk, false); }

    public boolean card(Object data) {
        boolean sent = send("card", data, false);
        if (sent) {
            synchronized (this) { emittedCards.add(data); }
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
            closed = true;        // 任何失败都关闭，避免重复 done 与日志 spam
            log.error("SSE send failed, messageId={}", messageId, e);
            return false;
        }
    }
}
```

- [ ] **Step 4: 跑测试，确认通过**

```bash
./mvnw test -Dtest=SseEventSenderTest
```

Expected: Tests run: 4, Failures: 0, Errors: 0.

---

### Task 1.3: 添加 aiTaskExecutor Bean

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java`

- [ ] **Step 1: 读取当前 AiConfig 内容**

```bash
cat backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java
```

记录现有 imports 与 @Configuration 类结构。

- [ ] **Step 2: 添加 aiTaskExecutor Bean**

在 `AiConfig` 类中**追加**（不替换其他 Bean）：

```java
import org.springframework.context.annotation.Bean;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// 在类内：
@Bean(name = "aiTaskExecutor", destroyMethod = "close")
public ExecutorService aiTaskExecutor() {
    return Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("ai-task-", 0).factory()
    );
}
```

- [ ] **Step 3: 验证编译**

```bash
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。如果 `Thread.ofVirtual()` 报错，确认 IDE 与 Maven 都用 JDK 21（Task 0.2/0.3 应已配置）。

- [ ] **Step 4: 跑全部测试确认无回归**

```bash
./mvnw test
```

Expected: 测试数量等于 Task 0.5 基线 + 4（新增 SseEventSenderTest）。

---

### Task 1.4: 提交 Phase 1

- [ ] **Step 1: 检查改动**

```bash
git status
```

Expected: 看到 3 个新文件 + 1 个修改文件：
```
new file:   backend/src/main/java/.../ai/dto/AiStreamEvent.java
new file:   backend/src/main/java/.../ai/stream/SseEventSender.java
new file:   backend/src/test/java/.../ai/stream/SseEventSenderTest.java
modified:   backend/src/main/java/.../ai/config/AiConfig.java
```

- [ ] **Step 2: 提交**

```bash
git add backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/dto/AiStreamEvent.java
git add backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSender.java
git add backend/src/test/java/com/snowvictor/renthousebackend/modules/ai/stream/SseEventSenderTest.java
git add backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/config/AiConfig.java
git commit -m "$(cat <<'EOF'
feat(ai): introduce SSE infrastructure abstractions

- AiStreamEvent record: single event protocol {messageId, type, data, ts}
- SseEventSender: encapsulates serialization, concurrency, disconnect handling,
  card buffering, and terminal atomicity (P8/P9/P10/P14)
- aiTaskExecutor Bean: virtual thread per task executor (P13)
- SseEventSender unit tests: 4 cases covering disconnect, history, NOOP, terminal

These abstractions are not yet wired to the chat service (Phase 2).
EOF
)"
```

**Rollback if needed:** `git revert HEAD`。

---

## Phase 2a: AiToolProvider Refactor (1 commit) ✅ COMPLETED — combined into Phase 2 commit `ea0f713`

**目标：** Tool 工厂改为 sender-based + dual entry，删除 ToolBundle/ToolRegistration，保留 PromptCapability + getPromptCapabilities。

### Task 2a.1: 准备 CAPABILITY_MAP

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`

- [ ] **Step 1: 读取当前文件，记录所有 tool name 与 capability text**

```bash
cat backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java
```

记录每个 tool 的 name（"searchHouses" / "getHouseDetail" / "getIncomeOverview" / "getPlatformIncomeOverview" / "listMyAppointments"）以及 capability title/summary 文本。

- [ ] **Step 2: 新增 CAPABILITY_MAP 静态字段**

在 `AiToolProvider` 类内**新增**（保留所有现有字段）：

```java
import java.util.Map;
import java.util.Objects;

// 类内：
private static final Map<String, PromptCapability> CAPABILITY_MAP = Map.of(
    "searchHouses",              new PromptCapability("房源搜索",
        "可根据城市、区县、预算、户型、整租/合租和关键词搜索可租房源，最多返回 5 条结果。"),
    "getHouseDetail",            new PromptCapability("房源详情",
        "可在已知房源 ID 时查看房源完整详情，包括租金、押金、付款方式、面积、朝向和配套信息。"),
    "getIncomeOverview",         new PromptCapability("收入概览",
        "可查询当前房东的累计收入、本月收入、待收款和今日收入等经营指标。"),
    "getPlatformIncomeOverview", new PromptCapability("平台收入概览",
        "可查询平台整体的累计收入、本月收入、待收款和今日收入等关键运营指标。"),
    "listMyAppointments",        new PromptCapability("预约记录查询",
        "可查询当前角色下的预约记录，支持按状态过滤并分页查看。")
);
```

⚠️ **PromptCapability 保持为内部 record**，不要改成顶级类（P5：避免 ToolCapabilityFormatter import 变更）。

- [ ] **Step 3: 编译验证**

```bash
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS（CAPABILITY_MAP 仅增量，不破坏现有逻辑）。

---

### Task 2a.2: 改造 getTools 双入口

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`

- [ ] **Step 1: 添加 SseEventSender import**

```java
import com.snowvictor.renthousebackend.modules.ai.stream.SseEventSender;
```

- [ ] **Step 2: 替换现有 getTools(role, userId)**

把现有：
```java
public List<ToolCallback> getTools(UserRoleEnum role, Long userId) {
    return getToolBundle(role, userId).tools();
}
```
改成：
```java
/** 同步入口：chat() 调用，无 SSE 通道 */
public List<ToolCallback> getTools(UserRoleEnum role, Long userId) {
    return getTools(role, userId, SseEventSender.NOOP);
}

/** SSE 入口：chatStreamV2() 调用 */
public List<ToolCallback> getTools(UserRoleEnum role, Long userId, SseEventSender sender) {
    return switch (role) {
        case TENANT   -> List.of(buildSearchHousesTool(sender),
                                 buildGetHouseDetailTool(sender),
                                 listMyAppointments(userId, role));
        case LANDLORD -> List.of(buildSearchHousesTool(sender),
                                 buildGetHouseDetailTool(sender),
                                 buildGetIncomeOverviewTool(userId),
                                 listMyAppointments(userId, role));
        case ADMIN    -> List.of(buildGetPlatformIncomeOverviewTool());
    };
}
```

- [ ] **Step 3: 替换 getPromptCapabilities 实现**

把现有：
```java
public List<PromptCapability> getPromptCapabilities(UserRoleEnum role, Long userId) {
    return buildRegistrations(role, userId, new ArrayList<>()).stream()
            .map(ToolRegistration::capability)
            .toList();
}
```
改成：
```java
/** 供 ToolCapabilityFormatter 使用（签名不变） */
public List<PromptCapability> getPromptCapabilities(UserRoleEnum role, Long userId) {
    return getTools(role, userId, SseEventSender.NOOP).stream()
            .map(tc -> CAPABILITY_MAP.get(tc.getToolDefinition().name()))
            .filter(Objects::nonNull)
            .toList();
}
```

- [ ] **Step 4: 编译（部分失败是正常的，旧 buildRegistrations / ToolBundle 还在用）**

```bash
./mvnw -q -DskipTests compile
```

Expected: 可能 BUILD SUCCESS（如果 buildRegistrations 还在），也可能 FAIL（提示 ToolRegistration 无引用）——后续 Step 删除时会修复。

---

### Task 2a.3: 改造每个 tool 方法签名

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`

- [ ] **Step 1: 改 buildSearchHousesTool 签名 + sender.card 直接发**

把现有 `buildSearchHousesTool(List<Map<String, Object>> houseCards)` 改成 `buildSearchHousesTool(SseEventSender sender)`。

把方法返回值从 `ToolRegistration` 改成 `ToolCallback`（去掉 register 包装）。

把现有：
```java
houses.forEach(h -> houseCards.add(toHouseCard(...)));
```
**严格使用 for 循环 + break**（P7）：
```java
for (HousePageVO h : houses) {
    if (!sender.card(toHouseCard(
            h.getId(),
            h.getTitle(),
            h.getDistrict(),
            buildRoomType(h.getRoomNum(), h.getHallNum(), h.getToiletNum()),
            h.getRent(),
            h.getCoverUrl(),
            h.getArea()))) {
        log.debug("client disconnected, abort card emission");
        break;
    }
}
```

完整方法替换为：
```java
private ToolCallback buildSearchHousesTool(SseEventSender sender) {
    return FunctionToolCallback.builder("searchHouses", (HouseSearchRequest req) -> {
                try {
                    HouseSearchRequest normalizedReq = HouseSearchInputNormalizer.normalize(req);
                    HouseUserCursorQueryDTO dto = new HouseUserCursorQueryDTO();
                    dto.setCity(normalizedReq.city());
                    dto.setCityAdcode(normalizedReq.cityAdcode());
                    dto.setDistrict(normalizedReq.district());
                    dto.setDistrictAdcode(normalizedReq.districtAdcode());
                    dto.setMinRent(normalizedReq.minRent());
                    dto.setMaxRent(normalizedReq.maxRent());
                    dto.setRoomType(normalizedReq.roomType());
                    dto.setRentType(normalizedReq.rentType());
                    dto.setKeyword(normalizedReq.keyword());
                    dto.setPageSize(AI_SEARCH_LIMIT);

                    CursorPageResult<HousePageVO> result = houseService.pageForUserCursor(dto);
                    List<HousePageVO> houses = result.getList() != null ? result.getList() : List.of();
                    List<HouseSearchResult> list = houses.stream()
                            .map(HouseSearchResult::from)
                            .toList();

                    if (list.isEmpty()) {
                        return "未找到符合条件的房源，建议放宽搜索条件（如调高预算或不限制区域）。";
                    }

                    // 关键：for + break 实时发卡片，断连即停
                    for (HousePageVO h : houses) {
                        if (!sender.card(toHouseCard(
                                h.getId(),
                                h.getTitle(),
                                h.getDistrict(),
                                buildRoomType(h.getRoomNum(), h.getHallNum(), h.getToiletNum()),
                                h.getRent(),
                                h.getCoverUrl(),
                                h.getArea()))) {
                            log.debug("client disconnected, abort card emission");
                            break;
                        }
                    }

                    return list;
                } catch (Exception e) {
                    log.error("searchHouses tool error", e);
                    return "房源搜索暂时不可用，请稍后再试。";
                }
            })
            .description("根据城市、区县、adcode、租金范围、户型、整租/合租、关键词搜索可租房源。"
                    + "返回最多5条匹配结果，包含房源ID、标题、地址、户型、月租金等信息。"
                    + "租客找房时使用此工具。")
            .inputType(HouseSearchRequest.class)
            .build();
}
```

- [ ] **Step 2: 改 buildGetHouseDetailTool 签名 + sender.card**

类似改造（详细参照 Step 1 模式）。原 `houseCards.add(...)` 替换为 `sender.card(...)`，无需 `break`（详情返回单条不需要循环）：

```java
private ToolCallback buildGetHouseDetailTool(SseEventSender sender) {
    return FunctionToolCallback.builder("getHouseDetail", (HouseDetailRequest req) -> {
                try {
                    if (req.houseId() == null) return "请提供房源ID。";
                    HouseDetailVO detail = houseService.getDetail(req.houseId());
                    if (detail == null) return "未找到该房源，可能已下架或不存在。";

                    sender.card(toHouseCard(
                            detail.getId(),
                            detail.getTitle(),
                            detail.getDistrict(),
                            detail.getRoomTypeStr(),
                            detail.getMonthlyRent(),
                            detail.getCoverUrl(),
                            detail.getArea()));

                    return HouseDetailResult.from(detail);
                } catch (Exception e) {
                    log.error("getHouseDetail tool error, houseId={}", req.houseId(), e);
                    return "获取房源详情失败，请稍后再试。";
                }
            })
            .description("根据房源ID获取房源完整详情，包含地址、户型、租金、押金、付款方式、"
                    + "面积、楼层、朝向、装修、配套设施、房东信息等。"
                    + "用户想了解某套房源的详细信息时使用此工具。")
            .inputType(HouseDetailRequest.class)
            .build();
}
```

- [ ] **Step 3: 改 buildGetIncomeOverviewTool / buildGetPlatformIncomeOverviewTool**

这两个 tool 不发卡片，签名只去掉 `register(...)` 包装即可：

```java
private ToolCallback buildGetIncomeOverviewTool(Long landlordId) {
    return FunctionToolCallback.builder("getIncomeOverview", (IncomeOverviewRequest req) -> {
                try {
                    IncomeOverviewVO overview = incomeService.getLandlordOverview(landlordId);
                    return IncomeOverviewResult.from(overview);
                } catch (Exception e) {
                    log.error("getIncomeOverview tool error, landlordId={}", landlordId, e);
                    return "收入概览暂时不可用，请稍后再试。";
                }
            })
            .description("获取当前房东的收入概览，包含累计收入、本月收入、待收款、今日收入等关键指标。"
                    + "适用于房东咨询经营情况。")
            .inputType(IncomeOverviewRequest.class)
            .build();
}

private ToolCallback buildGetPlatformIncomeOverviewTool() {
    return FunctionToolCallback.builder("getPlatformIncomeOverview", (IncomeOverviewRequest req) -> {
                try {
                    IncomeOverviewVO overview = incomeService.getPlatformOverview();
                    return IncomeOverviewResult.from(overview);
                } catch (Exception e) {
                    log.error("getPlatformIncomeOverview tool error", e);
                    return "平台收入概览暂时不可用，请稍后再试。";
                }
            })
            .description("获取平台整体收入概览，包含累计收入、本月收入、待收款、今日收入等关键指标。"
                    + "仅管理员场景使用。")
            .inputType(IncomeOverviewRequest.class)
            .build();
}
```

- [ ] **Step 4: 改 listMyAppointments 签名**

```java
private ToolCallback listMyAppointments(Long userId, UserRoleEnum role) {
    return FunctionToolCallback.builder("listMyAppointments", (AppointmentListRequest req) -> {
                try {
                    AppointmentQueryDTO dto = new AppointmentQueryDTO();
                    if (req != null) {
                        dto.setStatus(req.status());
                        dto.setPageNo(normalizePageNo(req.pageNo()));
                        dto.setPageSize(normalizePageSize(req.pageSize()));
                    } else {
                        dto.setPageNo(1);
                        dto.setPageSize(AI_APPOINTMENT_PAGE_SIZE);
                    }

                    Page<AppointmentDetailVO> page = role == UserRoleEnum.LANDLORD
                            ? appointmentService.landlordPageByUserId(userId, dto)
                            : appointmentService.myPageByUserId(userId, dto);

                    List<AppointmentDetailVO> records = page.getRecords() != null ? page.getRecords() : List.of();
                    List<AppointmentListResult.AppointmentItem> list = records.stream()
                            .map(AppointmentListResult::from)
                            .toList();
                    boolean hasMore = page.getCurrent() * page.getSize() < page.getTotal();
                    return new AppointmentListResult(
                            (int) page.getCurrent(),
                            (int) page.getSize(),
                            page.getTotal(),
                            hasMore,
                            list);
                } catch (Exception e) {
                    log.error("listMyAppointments tool error, role={}, userId={}", role, userId, e);
                    return "预约记录暂时不可用，请稍后再试。";
                }
            })
            .description("查询当前用户在当前角色下的预约记录。"
                    + "可按 status 过滤：0-待确认，1-已确认，2-已取消，3-已完成，4-已爽约。"
                    + "支持分页，默认第1页每页5条。")
            .inputType(AppointmentListRequest.class)
            .build();
}
```

---

### Task 2a.4: 删除 ToolBundle / ToolRegistration / 旧 build* 包装方法

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java`

- [ ] **Step 1: 删除 ToolBundle record**

定位类内：
```java
public record ToolBundle(List<ToolCallback> tools, List<Map<String, Object>> houseCards) {}
```
**删除整个 record**。

- [ ] **Step 2: 删除 ToolRegistration record**

定位类内：
```java
private record ToolRegistration(ToolCallback tool, PromptCapability capability) {}
```
**删除**。

- [ ] **Step 3: 删除 getToolBundle / buildRegistrations / buildTenantTools / buildLandlordTools / buildAdminTools / register 方法**

这些方法在新设计中都被 `getTools(role, userId, sender)` 内联的 switch 替代。删除：
- `public ToolBundle getToolBundle(...)`
- `private List<ToolRegistration> buildRegistrations(...)`
- `private List<ToolRegistration> buildTenantTools(...)`
- `private List<ToolRegistration> buildLandlordTools(...)`
- `private List<ToolRegistration> buildAdminTools(...)`
- `private ToolRegistration register(...)`

- [ ] **Step 4: 编译验证**

```bash
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。

如果出现 "AiChatServiceImpl 引用 getToolBundle 失败" 错误，**这是预期的**——会在 Phase 2b 修复。可以临时让 Phase 2b 立即开始。

⚠️ **如果想确认仅 AiChatServiceImpl 受影响**：
```bash
grep -rn "getToolBundle\|ToolBundle\|ToolRegistration" backend/src/main/java/
```
应只看到 `AiChatServiceImpl.java` 中的 `getToolBundle` 调用。

- [ ] **Step 5: 验证 ToolCapabilityFormatter 仍可编译**

```bash
./mvnw -q -DskipTests compile -pl backend
grep -n "getPromptCapabilities" backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/prompt/ToolCapabilityFormatter.java
```

Expected: ToolCapabilityFormatter 行 21 调用 `aiToolProvider.getPromptCapabilities(role, userId)`，签名兼容，编译通过。

---

### Task 2a.5: 提交 Phase 2a

- [ ] **Step 1: 验证测试**

```bash
./mvnw test
```

Expected: 与 Phase 1 测试数相同，全部通过。如果 AiChatServiceImpl 编译失败而导致测试无法运行，跳过此步骤进入 Phase 2b（提交也跳到 Phase 2 整体提交后再做）。

⚠️ **若编译失败仅在 AiChatServiceImpl**，**先做 Phase 2b**，把整个 Phase 2 当一个连贯改动；否则可以独立提交。

- [ ] **Step 2: 检查改动**

```bash
git diff backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java | head -80
```

- [ ] **Step 3: 提交（仅在编译通过时）**

```bash
git add backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/tools/AiToolProvider.java
git commit -m "$(cat <<'EOF'
refactor(ai): AiToolProvider sender-based dual entry

- Add CAPABILITY_MAP static lookup for prompt capabilities (P5)
- getTools dual entry: (role, userId) uses NOOP sender, (role, userId, sender) for SSE (P6)
- Each tool emits cards via sender.card() with for-break loop (P7)
- Delete ToolBundle / ToolRegistration / register / buildRegistrations
- ToolCapabilityFormatter unchanged (P5 promise honored)

This commit may not standalone-compile if AiChatServiceImpl still references
getToolBundle. Proceed to Phase 2b.
EOF
)"
```

如果不能独立编译，跳过 Step 3，把 Phase 2a 作为 Phase 2b 提交的一部分。

---

## Phase 2b: SSE Switch (1 commit) ✅ COMPLETED — combined into Phase 2 commit `ea0f713`

**目标：** AiChatService 接口与实现切换到 SseEmitter；删除 v1 端点；删除 buildEventJson；删除旧 DTO。

### Task 2b.1: 修改 AiChatService 接口

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/AiChatService.java`

- [ ] **Step 1: 更新 chatStreamV2 返回类型 + 删除 chatStream(v1)**

把现有：
```java
public interface AiChatService {
    String chat(...);
    Flux<String> chatStream(...);
    Flux<String> chatStreamV2(...);
}
```
改成：
```java
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AiChatService {
    String chat(String question, String sessionId, Long userId, UserRoleEnum role);
    SseEmitter chatStreamV2(String question, String sessionId, Long userId, UserRoleEnum role);
    // 删除 chatStream
}
```

移除 `import reactor.core.publisher.Flux;`。

---

### Task 2b.2: 重写 AiChatServiceImpl

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`

- [ ] **Step 1: 更新 imports + 字段**

替换 imports（删 Flux/AtomicLong，加 SseEmitter/Sender/ExecutorService 等）：
```java
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.modules.ai.memory.RedisChatMemory;
import com.snowvictor.renthousebackend.modules.ai.prompt.PromptAssembler;
import com.snowvictor.renthousebackend.modules.ai.service.AiChatService;
import com.snowvictor.renthousebackend.modules.ai.service.AiSessionService;
import com.snowvictor.renthousebackend.modules.ai.stream.SseEventSender;
import com.snowvictor.renthousebackend.modules.ai.tools.AiToolProvider;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import cn.hutool.core.date.DateUtil;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
```

字段段加 `aiTaskExecutor`：
```java
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiChatServiceImpl implements AiChatService {

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final AiSessionService aiSessionService;
    private final AiToolProvider aiToolProvider;
    private final PromptAssembler promptAssembler;
    private final RedisChatMemory redisChatMemory;

    @Qualifier("aiTaskExecutor")
    private final ExecutorService aiTaskExecutor;

    @Value("${spring.ai.openai.chat.options.model:deepseek-ai/DeepSeek-V3.2}")
    private String defaultModel;

    private static final long SSE_TIMEOUT_MS = 120_000L;
    // ...
}
```

- [ ] **Step 2: 保留 chat() 同步方法不动**

不要修改：
```java
@Override
public String chat(String question, String sessionId, Long userId, UserRoleEnum role) {
    // 现有实现保留
}
```

只把内部 `aiToolProvider.getTools(role, userId)` 调用确认走的是新双入口（应自动适配，因为新接口签名兼容）。

- [ ] **Step 3: 删除 chatStream(v1) 方法整个**

定位 `public Flux<String> chatStream(...)` 方法，**全部删除**。

- [ ] **Step 4: 重写 chatStreamV2 方法**

把现有 `chatStreamV2` 替换为：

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
                    return !ok;     // 客户端断连 → 取消上游订阅
                })
                .blockLast();   // Reactor 仅此一行

        sender.done();
        emitter.complete();

        // 边缘任务 1：会话元信息
        Thread.ofVirtual().start(() -> touchSessionMeta(sessionId, question, buf.toString()));

        // 边缘任务 2：卡片持久化
        List<Object> cards = sender.emittedCards();
        if (!cards.isEmpty()) {
            Thread.ofVirtual().start(() -> {
                try { redisChatMemory.addMetadata(sessionId, "house_cards", cards); }
                catch (Exception e) { log.warn("persist cards failed, sessionId={}", sessionId, e); }
            });
        }
    } catch (Exception e) {
        log.error("AI stream failed, messageId={}", messageId, e);
        sender.error("AI 回复失败：" + e.getMessage());
        try { emitter.complete(); } catch (Exception ignore) {}   // P11：必须 complete 释放 HTTP
    }
}
```

- [ ] **Step 5: 删除 buildEventJson 方法**

定位 `private String buildEventJson(...)` 方法，**全部删除**。

- [ ] **Step 6: touchSessionMeta 保留不变**

确认 `touchSessionMeta` 方法仍然存在且未被改动。

- [ ] **Step 7: 编译**

```bash
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。如果失败，错误信息可指导你回去修复。

---

### Task 2b.3: 修改 AiChatController

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`

- [ ] **Step 1: 替换 chatStream(v1) + chatStreamV2 整段**

把 Controller 的整体替换为：

```java
package com.snowvictor.renthousebackend.modules.ai.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.ai.dto.ChatDTO;
import com.snowvictor.renthousebackend.modules.ai.service.AiChatService;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "AI 模块")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
public class AiChatController {

    private final AiChatService aiChatService;

    @Operation(summary = "AI 智能对话", description = "同步对话，返回完整回答")
    @PostMapping("/chat")
    public Result<String> chat(@RequestBody @Valid ChatDTO chatDTO) {
        Long userId = StpUtil.getLoginIdAsLong();
        UserRoleEnum role = UserContext.getRole();
        String isolatedSessionId = userId + ":" + chatDTO.getSessionId();
        return Result.success(aiChatService.chat(
                chatDTO.getQuestion(), isolatedSessionId, userId, role));
    }

    @Operation(summary = "AI 流式对话(v2)", description = "SSE 流式 + 结构化卡片实时交错")
    @PostMapping(value = "/stream/v2", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStreamV2(@RequestBody @Valid ChatDTO chatDTO) {
        // 鉴权由 SaInterceptorAsyncGuard 在 REQUEST 阶段完成（Phase 2c 落地）
        Long userId = StpUtil.getLoginIdAsLong();
        UserRoleEnum role = UserContext.getRole();
        String isolatedSessionId = userId + ":" + chatDTO.getSessionId();
        return aiChatService.chatStreamV2(
                chatDTO.getQuestion(), isolatedSessionId, userId, role);
    }
    // 删除 chatStream（v1 端点）
}
```

⚠️ Phase 2c 之前 Sa-Token 还在排除 /ai/stream/v2，这里手动删除 try/catch 但**鉴权暂时无法工作**——属于过渡状态，Phase 2c 立即修复。

- [ ] **Step 2: 编译**

```bash
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。

---

### Task 2b.4: 删除 AiStreamEventDTO

**Files:**
- Delete: `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/dto/AiStreamEventDTO.java`

- [ ] **Step 1: 确认无引用**

```bash
grep -rn "AiStreamEventDTO" backend/src/
```

Expected: 无任何引用（旧 buildEventJson 已删除）。

- [ ] **Step 2: 删除文件**

```bash
rm backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/dto/AiStreamEventDTO.java
```

- [ ] **Step 3: 编译 + 测试**

```bash
./mvnw -q -DskipTests compile
./mvnw test
```

Expected: 编译成功；测试与 Phase 1 基线一致。

---

### Task 2b.5: 提交 Phase 2 (合并 2a + 2b)

⚠️ **如果 Phase 2a 没独立 commit**：把 2a + 2b 合并成一个 commit。

- [ ] **Step 1: 检查改动**

```bash
git status
git diff --stat
```

Expected:
```
deleted:    .../AiStreamEventDTO.java
modified:   .../AiChatController.java
modified:   .../AiChatService.java
modified:   .../AiChatServiceImpl.java
modified:   .../AiToolProvider.java   (如果 2a 没单独 commit)
```

- [ ] **Step 2: 提交**

```bash
git add backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/
git commit -m "$(cat <<'EOF'
feat(ai): migrate AI chat from Flux to SseEmitter + virtual threads

- AiChatService: chatStreamV2 returns SseEmitter (was Flux<String>)
- AiChatServiceImpl: rewrite chatStreamV2 with virtual thread + sender abstraction
  - takeUntil short-circuits LLM stream on client disconnect (P12)
  - catch path explicitly emitter.complete() to release HTTP (P11)
  - Virtual threads for edge tasks: session meta, card persistence
  - Reactor confined to single .takeUntil()...blockLast() expression
- AiChatController: drop manual checkLogin, delete v1 endpoint
- AiToolProvider: sender-based dual entry, real-time card emission (Phase 2a)
- Delete: AiStreamEventDTO, chatStream(v1), buildEventJson, ToolBundle, ToolRegistration

Note: /ai/stream/v2 auth is broken in this commit until Phase 2c lands the
SaInterceptorAsyncGuard.
EOF
)"
```

**Rollback if needed:** `git revert HEAD`。

---

## Phase 2c: Sa-Token Guard (1 commit) ✅ COMPLETED — commit `fa83984`

**目标：** 包 `SaInterceptorAsyncGuard`，移除 SSE 端点的拦截器排除项；SSE 端点真 HTTP 401。

### Task 2c.1: 改造 SaTokenConfig

**Files:**
- Modify: `backend/src/main/java/com/snowvictor/renthousebackend/common/config/SaTokenConfig.java`

- [ ] **Step 1: 读取当前文件**

```bash
cat backend/src/main/java/com/snowvictor/renthousebackend/common/config/SaTokenConfig.java
```

记录当前 notMatch 白名单与 excludePathPatterns。

- [ ] **Step 2: 整体替换为带守卫的实现**

写入：

```java
package com.snowvictor.renthousebackend.common.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 配置类
 * <p>
 * 用 SaInterceptorAsyncGuard 包装 SaInterceptor，处理：
 * - DispatcherType.ASYNC + SSE 路径：短路（避免 SaHolder.getRequest() 在异步线程上失效）
 * - SSE 端点鉴权失败：返回真实 HTTP 401（避免前端把 200+code=401 当空流）
 * </p>
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptorAsyncGuard())
                .addPathPatterns("/**")
                .order(-100);
        // 注意：不再 excludePathPatterns /ai/stream*，由守卫层在异步 dispatch 时短路
    }

    private static class SaInterceptorAsyncGuard implements HandlerInterceptor {
        private final SaInterceptor delegate = new SaInterceptor(handle -> {
            SaRouter.match("/**")
                    .notMatch(
                            // 认证相关
                            "/auth/login",
                            "/auth/register",
                            "/auth/captcha",

                            // 字典公开接口
                            "/dict/list/**",
                            "/dict/children/**",

                            // 房源公开浏览接口
                            "/house/page",
                            "/house/search",
                            "/house/home-stats",
                            "/house/nearby",
                            "/house/*",

                            // 注意：/ai/stream/v2 不再在 notMatch 中
                            // 由守卫层处理 ASYNC dispatch 短路 + REQUEST 阶段正常鉴权

                            // Swagger / 静态资源 / 健康检查
                            "/doc.html",
                            "/v3/api-docs/**",
                            "/swagger-ui/**",
                            "/swagger-resources/**",
                            "/webjars/**",
                            "/favicon.ico",
                            "/static/**",
                            "/public/**",
                            "/actuator/**",
                            "/error"
                    )
                    .check(r -> StpUtil.checkLogin());
            SaRouter.match("/admin/**")
                    .check(r -> StpUtil.checkRole("ADMIN"));
        });

        @Override
        public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler)
                throws Exception {
            // ① ASYNC dispatch 短路：仅 SSE 端点放行，其余非 SSE 的 ASYNC 继续走正常拦截器
            //   ⚠️ 必须用 && isSseEndpoint(req) 限定后才 return true。
            //   错误写法 return isSseEndpoint(req); 会在非 SSE ASYNC 时返回 false 直接阻塞请求。
            if (req.getDispatcherType() == DispatcherType.ASYNC && isSseEndpoint(req)) {
                return true;
            }

            try {
                return delegate.preHandle(req, res, handler);
            } catch (NotLoginException e) {
                // ② SSE 端点：返回真实 HTTP 401，前端 response.ok === false 走错误分支
                if (isSseEndpoint(req)) {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"code\":401,\"message\":\"未登录或登录已失效\"}");
                    res.getWriter().flush();
                    return false;
                }
                throw e;  // 非 SSE：保持原约定，由 GlobalExceptionHandler 处理为 200+code=401
            }
        }

        /** 路径判断剥离 contextPath，兼容网关前缀 */
        private static boolean isSseEndpoint(HttpServletRequest req) {
            String path = req.getRequestURI();
            String ctx = req.getContextPath();
            if (ctx != null && !ctx.isEmpty() && path.startsWith(ctx)) {
                path = path.substring(ctx.length());
            }
            return path.startsWith("/ai/stream");
        }
    }
}
```

- [ ] **Step 3: 编译**

```bash
./mvnw -q -DskipTests compile
```

Expected: BUILD SUCCESS。

---

### Task 2c.2: curl 验证 4 条 401 路径

**Files:**
- N/A（运行时验证）

- [ ] **Step 1: 启动后端**

```bash
cd backend
./mvnw spring-boot:run
```

等待 "Started Application"。

- [ ] **Step 2: 测试无 token 请求 → 应返回 HTTP 401**

```bash
curl -i -X POST http://localhost:8080/ai/stream/v2 \
  -H "Content-Type: application/json" \
  -d '{"question":"hi","sessionId":"test"}'
```

Expected:
```
HTTP/1.1 401
Content-Type: application/json;charset=UTF-8
{"code":401,"message":"未登录或登录已失效"}
```

⚠️ **不应该是** `HTTP 200` + body code=401。

- [ ] **Step 3: 测试合法 token → 应正常流式输出**

先登录拿 token（具体接口看项目），然后：

```bash
curl -N -X POST http://localhost:8080/ai/stream/v2 \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <YOUR_TOKEN>" \
  -d '{"question":"hi","sessionId":"test_2c2"}'
```

Expected: 看到流式 SSE 输出，每条事件形如：
```
data: {"messageId":"m_1735988123456","type":"text","data":"你好","ts":1735988123456}
data: {"messageId":"m_1735988123456","type":"text","data":"！","ts":1735988123457}
data: {"messageId":"m_1735988123456","type":"done","data":null,"ts":1735988123890}
```

- [ ] **Step 4: 测试同步端点（/ai/chat）仍走原 401 约定**

```bash
curl -i -X POST http://localhost:8080/ai/chat \
  -H "Content-Type: application/json" \
  -d '{"question":"hi","sessionId":"test"}'
```

Expected: HTTP 200 + body `{"code":401,"message":"...请先登录"}`（保持原约定，未受影响）。

- [ ] **Step 5: 关闭后端**

```
Ctrl+C
```

---

### Task 2c.3: 提交 Phase 2c

- [ ] **Step 1: 验证测试**

```bash
./mvnw test
```

Expected: 全部通过。

- [ ] **Step 2: 提交**

```bash
git add backend/src/main/java/com/snowvictor/renthousebackend/common/config/SaTokenConfig.java
git commit -m "$(cat <<'EOF'
feat(auth): SaInterceptorAsyncGuard for SSE async dispatch + true 401

- Wrap SaInterceptor with HandlerInterceptor that:
  - Short-circuits ASYNC dispatch only for SSE paths (P3)
  - Returns true HTTP 401 for SSE endpoints on auth failure (P2)
  - Strips contextPath for path matching (P4)
- Remove /ai/stream*, /ai/stream/v2 from notMatch and excludePathPatterns
  (auth now flows through interceptor uniformly)
- Verified: curl 4 paths confirm correct 401 / streaming / sync behaviors
EOF
)"
```

**Rollback if needed:** `git revert HEAD`。

---

## Phase 3a: Frontend Domain + Store (1 commit) ✅ COMPLETED — commit `6cdc573`

**目标：** 前端域模型从 parts 改成 segments；reducer 简化；Markdown 围栏兜底；store 重构 startAssistantStream / regenerate；401 公共函数。

### Task 3a.1: 重写 types.ts

**Files:**
- Modify: `h5/src/modules/ai/domain/types.ts`

- [ ] **Step 1: 备份现有内容（可选）**

```bash
cp h5/src/modules/ai/domain/types.ts h5/src/modules/ai/domain/types.ts.bak
```

- [ ] **Step 2: 整体替换文件内容**

写入：

```ts
/**
 * AI 对话模块 - 核心类型定义
 *
 * @module ai/domain/types
 */

// ==================== 流阶段 ====================

export type StreamPhase =
  | 'idle'
  | 'session_preparing'
  | 'history_loading'
  | 'sending'
  | 'streaming'
  | 'done'
  | 'error'
  | 'cancelled'

// ==================== 会话 ====================

export interface AiSession {
  sessionId: string
  title: string
  lastPreview: string
  lastActiveAt: number
  msgCount: number
  createdAt?: number
}

// ==================== 消息 ====================

export type MessageStatus = 'pending' | 'streaming' | 'done' | 'error'
export type MessageRole = 'user' | 'ai'

export interface AiMessage {
  /** 稳定本地 ID，整个生命周期不变 */
  id: string
  /** 后端首事件返回的 messageId，仅记录，不参与 UI 寻址 */
  backendMessageId?: string
  sessionId: string
  role: MessageRole
  status: MessageStatus
  ts: number
  /** 时间线（按到达顺序追加） */
  segments: Segment[]
  /** 用户消息内容，仅 role==='user' 使用 */
  content?: string
}

// ==================== Segment（时间线条目）====================

export interface HouseCardData {
  houseId: string | number
  title: string
  coverUrl?: string
  district?: string
  roomType?: string
  area?: number | string
  monthlyRent?: number | string
  [key: string]: unknown
}

export type Segment =
  | { kind: 'text';  content: string; html: string }
  | { kind: 'card';  data: HouseCardData }
  | { kind: 'error'; message: string }

// ==================== SSE 事件（单一类型）====================

export interface AiStreamEvent {
  messageId: string
  type: 'text' | 'card' | 'error' | 'done'
  data: unknown
  ts?: number
}

// ==================== Store 状态 ====================

export interface StreamState {
  phase: StreamPhase
  sessionId: string | null
  messageId: string | null
  abortController: AbortController | null
  error: string | null
}

export interface HistoryState {
  loading: boolean
  loaded: boolean
  cursor: string | null
  hasMore: boolean
  error: string | null
}

// ==================== API 响应 ====================

export interface SessionListResponse {
  list: AiSession[]
  total?: number
  hasMore?: boolean
}

export interface HistoryMessageResponse {
  list: Array<{
    id?: string
    role: 'user' | 'assistant' | 'system'
    content: string
    cards?: HouseCardData[]
    createdAt?: number
  }>
  hasMore?: boolean
}
```

- [ ] **Step 3: 验证（无单测，靠 tsc）**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -50
```

Expected: 出现 **预期的** 编译错误，提示某些文件还在引用旧的 `AiPart`、`MarkdownTextPart` 等——这些会在后续 Task 修复。**记录错误数**作为 baseline。

---

### Task 3a.2: 简化 applyStreamEvent.ts

**Files:**
- Modify: `h5/src/modules/ai/domain/applyStreamEvent.ts`

- [ ] **Step 1: 整体替换文件内容**

写入：

```ts
/**
 * AI 对话模块 - 流事件 Reducer
 *
 * 单一 reducer：根据事件更新消息的 segments 与状态
 *
 * @module ai/domain/applyStreamEvent
 */

import { renderMarkdown } from '../infra/markdown'
import type { AiMessage, AiStreamEvent, Segment, HouseCardData } from './types'

export function applyStreamEvent(msg: AiMessage, event: AiStreamEvent): void {
  switch (event.type) {
    case 'text': {
      const chunk = String(event.data ?? '')
      if (!chunk) return
      const last = msg.segments[msg.segments.length - 1]
      if (last?.kind === 'text') {
        last.content += chunk
        last.html = renderMarkdown(last.content)
      } else {
        msg.segments.push({
          kind: 'text',
          content: chunk,
          html: renderMarkdown(chunk)
        })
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

/** 创建空的 AI 消息 */
export function createEmptyAiMessage(id: string, sessionId: string): AiMessage {
  return {
    id,
    sessionId,
    role: 'ai',
    status: 'streaming',
    ts: Date.now(),
    segments: []
  }
}

/** 生成唯一 ID */
export function generateId(prefix = ''): string {
  const ts = Date.now().toString(36)
  const rnd = Math.random().toString(36).slice(2, 8)
  return prefix ? `${prefix}_${ts}_${rnd}` : `${ts}_${rnd}`
}
```

注意：**已删除** `StreamContext` 接口、`createEmptyPart`、`mergePartData` 等旧导出。

- [ ] **Step 2: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -30
```

Expected: 错误数 ≤ Task 3a.1 baseline（applyStreamEvent 不再贡献新错误）。

---

### Task 3a.3: 强化 markdown.ts

**Files:**
- Modify: `h5/src/modules/ai/infra/markdown.ts`

- [ ] **Step 1: 在 markdown.ts 顶部加常量**

在 `marked.setOptions(...)` 之后，新增：

```ts
const LARGE_TEXT_THRESHOLD = 2048

/** 流式期间不闭合的 ``` 围栏自动补齐，防止 marked 把后续文本当代码块渲染 */
export function balanceFences(md: string): string {
  const count = (md.match(/```/g) || []).length
  return count % 2 === 1 ? md + '\n```' : md
}
```

- [ ] **Step 2: 改造 safeMarkdownToHtml**

把现有：
```ts
export function safeMarkdownToHtml(markdown: string): string {
  if (!markdown) return ''
  try {
    const raw = marked.parse(markdown)
    const html = typeof raw === 'string' ? raw : ''
    return DOMPurify.sanitize(html, DOMPURIFY_CONFIG) as string
  } catch (e) {
    console.error('Markdown parse error:', e)
    return escapeHtml(markdown)
  }
}
```
**改成**：
```ts
export function renderMarkdown(md: string): string {
  if (!md) return ''
  if (md.length > LARGE_TEXT_THRESHOLD) return escapeHtml(md)   // 大文本降级
  try {
    const balanced = balanceFences(md)
    const raw = marked.parse(balanced)
    return DOMPurify.sanitize(typeof raw === 'string' ? raw : '', DOMPURIFY_CONFIG) as string
  } catch (e) {
    console.error('Markdown parse error:', e)
    return escapeHtml(md)
  }
}

/** 向后兼容 alias */
export const safeMarkdownToHtml = renderMarkdown
```

- [ ] **Step 3: 保留 createMarkdownPipeline，但不再被使用**

`createMarkdownPipeline` 函数仍在文件内可以保留（非破坏性），但不再从模块出口暴露（Phase 3c 处理）。

- [ ] **Step 4: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -30
```

Expected: markdown.ts 不引入新错误。

---

### Task 3a.4: 更新 sseClient.ts 终态识别 + 401

**Files:**
- Modify: `h5/src/modules/ai/infra/sseClient.ts`

- [ ] **Step 1: 把响应 200/non-200 分支改成"401 解析 JSON 错误"**

定位：
```ts
.then(async (response) => {
  clearTimeout(timeoutId)
  if (!response.ok) {
    const error = new Error(`HTTP ${response.status}`)
    error.name = 'HttpError'
    throw error
  }
  // ...
})
```
改成：
```ts
.then(async (response) => {
  clearTimeout(timeoutId)
  if (!response.ok) {
    let errorMsg = `HTTP ${response.status}`
    try {
      const body = await response.json()
      if (body?.message) errorMsg = body.message
    } catch { /* 非 JSON，用默认 errorMsg */ }
    const error = new Error(errorMsg)
    error.name = response.status === 401 ? 'UnauthorizedError' : 'HttpError'
    throw error
  }
  // ...
})
```

- [ ] **Step 2: 在事件循环之前声明 `terminalSeen`**

定位 `let buffer = ''`，在它之后**新增**：
```ts
const TERMINAL_TYPES = new Set(['done', 'error'])
let terminalSeen = false
```

- [ ] **Step 3: 把 `(evt as any).event === 'done'` 改成 `evt.type` 判别**

定位**所有**：
```ts
if ((evt as any).event === 'done') {
  isConnected = false
  onDone(version)
  return
}
```

替换成：
```ts
if (TERMINAL_TYPES.has(evt.type)) {
  terminalSeen = true
  isConnected = false
  onDone(version)
  return
}
```

⚠️ 注意 sseClient.ts 当前在两处出现这个判断（一次在 last-line 处理，一次在主循环），都要替换。

- [ ] **Step 4: 在 reader EOF 分支加 terminalSeen 守卫**

定位：
```ts
if (done) {
  // 处理 buffer 中残留的最后一行
  // ...
  isConnected = false
  onDone(version)
  return
}
```

把末尾的 `isConnected = false; onDone(version); return` 改成：
```ts
if (!terminalSeen) {
  isConnected = false
  onDone(version)
}
return
```

- [ ] **Step 5: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -30
```

Expected: sseClient.ts 编译通过。

---

### Task 3a.5: 在 auth.js 追加 notifyAuthInvalid

**Files:**
- Modify: `h5/src/utils/auth.js`

- [ ] **Step 1: 阅读现有内容**

```bash
cat h5/src/utils/auth.js
```

记录当前 imports 与 export 函数。

- [ ] **Step 2: 在文件末尾追加 notifyAuthInvalid**

```js
import { showToast } from 'vant'
import router from '@/router'
import { useUserStore } from '@/stores/userStore'
import { useMessageStore } from '@/stores/messageStore'

let isAuthInvalidHandling = false

/**
 * 公共 401 处理：清理用户状态 + Toast 提示 + 跳转登录页
 *
 * 同时被 axios 拦截器（utils/request.js）与 SSE store（modules/ai）调用，
 * 避免重复实现。SSE 场景无需 token snapshot 比较（fetch 没有重试场景）。
 *
 * @param {string} [message='登录已过期，请重新登录'] - 提示消息
 */
export function notifyAuthInvalid(message) {
  if (isAuthInvalidHandling) return
  isAuthInvalidHandling = true

  try {
    const userStore = useUserStore()
    const messageStore = useMessageStore()
    userStore.token = ''
    userStore.userInfo = {}
    messageStore.clear()
    clearAuth()

    showToast(message || '登录已过期，请重新登录')

    const currentPath = router.currentRoute.value.fullPath || '/'
    router.replace(`/login?redirect=${encodeURIComponent(currentPath)}`)
  } finally {
    // 短暂延迟避免重复触发
    setTimeout(() => { isAuthInvalidHandling = false }, 500)
  }
}
```

⚠️ 上面的 `useUserStore` / `useMessageStore` / `router` 路径以**项目实际路径为准**（参考 `h5/src/utils/request.js` 的 import 形式，应该一致）。如果 router 是命名导出，调整 import。

- [ ] **Step 3: tsc 验证（这是 .js 文件，不会被 tsc 检查；只确认 vite 能 resolve）**

```bash
cd h5
npm run build 2>&1 | tail -20
```

Expected: BUILD SUCCESS（如失败、提示 import 错误，调整路径）。

---

### Task 3a.6: 重构 request.js 调用 notifyAuthInvalid

**Files:**
- Modify: `h5/src/utils/request.js`

- [ ] **Step 1: 读取现有 handleAuthInvalid 实现**

```bash
sed -n '50,140p' h5/src/utils/request.js
```

定位 `handleAuthInvalid` 函数（应在 line 75 附近），以及 `isAuthInvalidHandling` 变量。

- [ ] **Step 2: 在 import 段引入 notifyAuthInvalid**

把 `import { getToken } from "@/utils/auth";` 改成：
```js
import { getToken, notifyAuthInvalid } from "@/utils/auth";
```

- [ ] **Step 3: 替换 handleAuthInvalid 内部清理逻辑**

定位：
```js
if (!isAuthInvalidHandling) {
  isAuthInvalidHandling = true;
  const userStore = useUserStore();
  const messageStore = useMessageStore();
  userStore.token = "";
  userStore.userInfo = {};
  messageStore.clear();
  clearAuth();
  if (config?.skipAuthToast !== true) {
    showToast(message || "登录已过期，请重新登录");
  }
  // ... 跳转登录页逻辑
}
```

替换为：
```js
if (config?.skipAuthToast !== true) {
  notifyAuthInvalid(message);
} else {
  // skipAuthToast 场景：仍清理 store，但不触发 toast 与跳转
  const userStore = useUserStore();
  const messageStore = useMessageStore();
  userStore.token = "";
  userStore.userInfo = {};
  messageStore.clear();
  clearAuth();
}
```

⚠️ 保留 `handleAuthInvalid` 前面的 token snapshot 比较（line 80-86 `if (requestToken && currentToken && requestToken !== currentToken)`），这是 axios 特有的并发保护。

- [ ] **Step 4: 移除 request.js 内不再使用的 imports**

如果 `useUserStore` / `useMessageStore` / `clearAuth` / `showToast` 在 request.js 中只剩 skipAuthToast 分支用了，可以保留；如果完全不用了，删除 import 行（建议保留，避免引入二次问题）。

`isAuthInvalidHandling` 模块变量也可以删除（已迁移到 auth.js）。

- [ ] **Step 5: 验证 build**

```bash
cd h5
npm run build 2>&1 | tail -10
```

Expected: BUILD SUCCESS。

---

### Task 3a.7: 重构 useAiChatStore.ts

**Files:**
- Modify: `h5/src/modules/ai/stores/useAiChatStore.ts`

⚠️ 这是本 Phase 工作量最大的一步。建议保留备份：

```bash
cp h5/src/modules/ai/stores/useAiChatStore.ts h5/src/modules/ai/stores/useAiChatStore.ts.bak
```

- [ ] **Step 1: 调整 imports**

替换文件顶部 import 段：

```ts
import { defineStore } from 'pinia'
import { ref, reactive, computed } from 'vue'
import type {
  AiSession,
  AiMessage,
  Segment,
  HouseCardData,
  StreamPhase,
  StreamState,
  HistoryState,
  AiStreamEvent
} from '../domain/types'
import {
  generateId,
  createEmptyAiMessage,
  applyStreamEvent
} from '../domain/applyStreamEvent'
import {
  createAiSession,
  listAiSessions,
  listAiSessionMessages,
  updateAiSessionTitle,
  deleteAiSession
} from '../infra/aiRepository'
import { createSseClient } from '../infra/sseClient'
import { renderMarkdown } from '../infra/markdown'
import { notifyAuthInvalid } from '@/utils/auth'
```

⚠️ 删除：`AiMessageWithParts / AiPart / MarkdownTextPart / HouseCardPart / ActionButtonsPart / CitationListPart / ErrorNoticePart` 类型 import；`createEmptyPart / mergePartData / StreamContext` 函数 import；`safeMarkdownToHtml / createMarkdownPipeline` 不再用。

- [ ] **Step 2: 删除 partMap 与 mdPipeline 相关字段**

定位：
```ts
const partMap = reactive<Record<string, AiPart>>({})

const mdPipeline = createMarkdownPipeline({
    onRendered: (partId, html) => { /* ... */ }
})
```
**全部删除**。

- [ ] **Step 3: 简化 activeMessages**

把：
```ts
const activeMessages = computed<AiMessageWithParts[]>(() => {
    const sessionId = activeSessionId.value
    if (!sessionId) return []
    const ids = messageOrderBySession[sessionId] || []
    return ids
        .map(id => messageMap[id])
        .filter(Boolean)
        .map(msg => enrichMessage(msg))
})
```
改成：
```ts
const activeMessages = computed<AiMessage[]>(() => {
    const sid = activeSessionId.value
    if (!sid) return []
    return (messageOrderBySession[sid] || [])
        .map(id => messageMap[id])
        .filter(Boolean)
})
```

- [ ] **Step 4: 替换 sendQuestion 与新增 startAssistantStream**

定位整个 `sendQuestion` 函数 + 内部 `createStreamContext` 辅助方法，**全部删除**。

新增：

```ts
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
        onEvent: (e: AiStreamEvent, v: number) => {
            if (!sseClient.isCurrent(v)) return
            const msg = messageMap[aiMsgId]
            if (!msg) return
            if (!msg.backendMessageId && e.messageId) {
                msg.backendMessageId = e.messageId
            }
            applyStreamEvent(msg, e)
        },
        onDone: (v: number) => {
            if (!sseClient.isCurrent(v)) return
            handleStreamDone(sessionId, aiMsgId)
        },
        onError: (error: Error, v: number) => {
            if (!sseClient.isCurrent(v)) return
            handleStreamError(sessionId, aiMsgId, error)
        }
    })

    streamState.abortController = controller
    streamState.phase = 'streaming'
    return aiMsgId
}

async function sendQuestion(question: string): Promise<{ userMsgId: string; aiMsgId: string } | null> {
    if (!canSend.value) return null
    const trimmed = question.trim()
    if (!trimmed) return null

    try {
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
    } catch (e) {
        console.error('sendQuestion error:', e)
        streamState.phase = 'error'
        streamState.error = e instanceof Error ? e.message : '发送失败'
        return null
    }
}
```

- [ ] **Step 5: 重写 regenerate**

把现有：
```ts
async function regenerate(messageId: string): Promise<void> {
    const msg = messageMap[messageId]
    // ...
    msg.partIds.forEach(pid => delete partMap[pid])
    delete messageMap[messageId]
    ids.splice(msgIndex, 1)
    await sendQuestion(userMsg.content)   // 错误：会重复创建 user
}
```
改成：
```ts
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
```

- [ ] **Step 6: 重写 handleStreamDone / handleStreamError**

找到这两个函数，**整体替换**：

```ts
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
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null

    if (error.name === 'UnauthorizedError') {
        notifyAuthInvalid(error.message)
    }
}
```

- [ ] **Step 7: 简化 cancelStreaming**

```ts
function cancelStreaming(): void {
    sseClient.abort()

    const activeMessageId = streamState.messageId
    if (activeMessageId) {
        const msg = messageMap[activeMessageId]
        if (msg) {
            if (msg.segments.length === 0) {
                removeMessageFromSession(msg.sessionId, activeMessageId)
            } else {
                if (msg.status === 'streaming') msg.status = 'done'
            }
        }
    }

    streamState.phase = 'idle'
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null
    streamState.error = null
}
```

- [ ] **Step 8: 重写 fetchRecentHistory 用 segments**

定位 `fetchRecentHistory` 函数。把内部消息构造逻辑改成：

```ts
messages.forEach((item: any, index: number) => {
    const role = item.role === 'assistant' || item.role === 'system' ? 'ai' : 'user'
    const msgId = item.id || `history_${sessionId}_${index}`
    const timestamp = normalizeMessageTimestamp(item.createdAt)

    if (existingMsgIds.has(msgId)) {
        ids.push(msgId)
        return
    }

    if (role === 'user') {
        messageMap[msgId] = {
            id: msgId, sessionId, role: 'user',
            status: 'done', ts: timestamp, segments: [],
            content: item.content || ''
        }
    } else {
        const segments: Segment[] = []
        if (item.content) {
            segments.push({
                kind: 'text',
                content: item.content,
                html: renderMarkdown(item.content)
            })
        }
        if (item.cards?.length) {
            item.cards.forEach((card: HouseCardData) => {
                segments.push({ kind: 'card', data: card })
            })
        }
        messageMap[msgId] = {
            id: msgId, sessionId, role: 'ai',
            status: 'done', ts: timestamp, segments
        }
    }
    ids.push(msgId)
})
```

- [ ] **Step 9: 删除 enrichMessage 辅助函数**

定位：
```ts
function enrichMessage(msg: AiMessage): AiMessageWithParts {
    return { ...msg, parts: msg.partIds.map(pid => partMap[pid]).filter(Boolean) }
}
```
**删除**。

- [ ] **Step 10: 删除 deleteSessionById 内的 partMap 清理**

定位：
```ts
const msgIds = messageOrderBySession[sessionId] || []
msgIds.forEach(id => {
    const msg = messageMap[id]
    if (msg) {
        msg.partIds.forEach(pid => delete partMap[pid])
        delete messageMap[id]
    }
})
```
改成：
```ts
const msgIds = messageOrderBySession[sessionId] || []
msgIds.forEach(id => { delete messageMap[id] })
```

- [ ] **Step 11: 修改 store return 段**

确保 return 段移除 `partMap`、`enrichMessage` 等不再存在的属性，保留：
```ts
return {
    sessionOrder, sessionOrderList, sessionMap, activeSessionId, messageOrderBySession,
    messageMap, streamState, historyStateBySession,
    activeSession, currentSessionTitle, activeMessages, canSend, isBusy, isStreaming,
    activeHistoryState,
    bootstrap, fetchSessions, ensureSession, switchSession, createNewSession,
    fetchRecentHistory, loadMoreHistory, sendQuestion, cancelStreaming,
    renameSession, deleteSessionById, regenerate
}
```

- [ ] **Step 12: 验证 tsc 无新错误**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -50
```

Expected: 错误数 ≤ Phase 3a 之前；剩余错误应仅来自渲染层（Phase 3b 处理）。

- [ ] **Step 13: 删除备份文件**

```bash
rm h5/src/modules/ai/stores/useAiChatStore.ts.bak
rm -f h5/src/modules/ai/domain/types.ts.bak
```

---

### Task 3a.8: 提交 Phase 3a

- [ ] **Step 1: 检查改动**

```bash
git status
git diff --stat | tail -20
```

Expected: 变化大致：
```
modified:   h5/src/modules/ai/domain/applyStreamEvent.ts
modified:   h5/src/modules/ai/domain/types.ts
modified:   h5/src/modules/ai/infra/markdown.ts
modified:   h5/src/modules/ai/infra/sseClient.ts
modified:   h5/src/modules/ai/stores/useAiChatStore.ts
modified:   h5/src/utils/auth.js
modified:   h5/src/utils/request.js
```

- [ ] **Step 2: 提交**

```bash
git add h5/src/modules/ai/domain/ h5/src/modules/ai/infra/ h5/src/modules/ai/stores/ h5/src/utils/
git commit -m "$(cat <<'EOF'
refactor(ai-h5): domain + store rebuilt around segments timeline

- types.ts: AiMessage segments[] replaces parts/partIds; AiStreamEvent unified
- applyStreamEvent.ts: 4-case reducer (text/card/error/done), ~50 lines
- markdown.ts: renderMarkdown with 2KB threshold + balanceFences (P17)
- sseClient.ts: terminal detection via evt.type, terminalSeen guard, 401 parse
- useAiChatStore.ts: stable local id + backendMessageId (P16), startAssistantStream
  splitting prevents duplicate user msg in regenerate (P18), AbortController
  preserved (P20), notifyAuthInvalid wired (P21)
- utils/auth.js: notifyAuthInvalid extracted, shared across axios + SSE (P21)
- utils/request.js: handleAuthInvalid delegates to notifyAuthInvalid

Renderers still reference deleted types; fixed in Phase 3b.
EOF
)"
```

**Rollback if needed:** `git revert HEAD`。

---

## Phase 3b: Frontend Renderers (1 commit) ✅ COMPLETED — commit `1e3702e`

**目标：** 渲染器组件改造（保留文件名）；新建 ErrorSegment.vue；删 3 个废弃组件；AiMessageList 类型修复；AiChatShell streamingProgressKey 改造。

### Task 3b.1: 改造 MarkdownPart.vue

**Files:**
- Modify: `h5/src/modules/ai/components/renderers/MarkdownPart.vue`

- [ ] **Step 1: 替换 prop 类型与模板**

写入：

```vue
<script setup lang="ts">
/**
 * AI 对话模块 - Markdown 文本段渲染器
 *
 * 接受 segment（不是 part），渲染 segment.html。
 */

import { computed, type PropType } from 'vue'
import { useRouter } from 'vue-router'
import type { Segment } from '../../domain/types'

type TextSegment = Extract<Segment, { kind: 'text' }>

const props = defineProps({
  segment: {
    type: Object as PropType<TextSegment>,
    required: true
  }
})

const router = useRouter()
const htmlContent = computed(() => props.segment.html || '')

function handleClick(e: MouseEvent) {
  const target = e.target as HTMLElement
  const anchor = target.closest('a')
  if (!anchor) return
  const href = anchor.getAttribute('href')
  if (href && href.startsWith('/')) {
    e.preventDefault()
    router.push(href)
  }
}
</script>

<template>
  <div class="md-content ai-markdown-content" v-html="htmlContent" @click="handleClick"></div>
</template>

<style scoped lang="scss">
.md-content {
  width: 100%;
}
</style>
```

---

### Task 3b.2: 改造 HouseCardPart.vue

**Files:**
- Modify: `h5/src/modules/ai/components/renderers/HouseCardPart.vue`

- [ ] **Step 1: 修改 prop 与内部访问**

读取现有文件：
```bash
cat h5/src/modules/ai/components/renderers/HouseCardPart.vue | head -60
```

把 prop 类型从 `HouseCardPart` 改成 `Extract<Segment, { kind: 'card' }>`，内部 `props.part.data` 访问改为 `props.segment.data`。

具体修改片段（文件可能含较多 styles，仅改 script + template）：

```vue
<script setup lang="ts">
import { computed, type PropType } from 'vue'
import type { Segment } from '../../domain/types'

type CardSegment = Extract<Segment, { kind: 'card' }>

const props = defineProps({
  segment: {
    type: Object as PropType<CardSegment>,
    required: true
  }
})

const data = computed(() => props.segment.data)
// 后续所有 props.part.data 改为 data.value 或 props.segment.data
// ...
</script>
```

template 中 `part.data.xxx` 全部替换为 `segment.data.xxx`（或借用 computed `data.xxx`）。styles 不动。

---

### Task 3b.3: 新建 ErrorSegment.vue

**Files:**
- Create: `h5/src/modules/ai/components/renderers/ErrorSegment.vue`

- [ ] **Step 1: 创建文件**

写入：

```vue
<script setup lang="ts">
/**
 * AI 对话模块 - 错误段渲染器
 */
import { type PropType } from 'vue'
import type { Segment } from '../../domain/types'

type ErrorSegment = Extract<Segment, { kind: 'error' }>

defineProps({
  segment: {
    type: Object as PropType<ErrorSegment>,
    required: true
  }
})
</script>

<template>
  <div class="error-segment">
    <span class="error-icon" aria-hidden="true">⚠️</span>
    <span class="error-text">{{ segment.message }}</span>
  </div>
</template>

<style scoped lang="scss">
.error-segment {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(229, 62, 62, 0.08);
  color: #c53030;
  font-size: 13px;
  line-height: 1.5;
  border: 1px solid rgba(229, 62, 62, 0.16);
}
.error-icon {
  font-size: 14px;
  flex-shrink: 0;
}
.error-text {
  word-break: break-word;
}
</style>
```

---

### Task 3b.4: 修复 AiMessageList.vue 类型

**Files:**
- Modify: `h5/src/modules/ai/components/AiMessageList.vue`

- [ ] **Step 1: 替换 line 10 的 import**

把：
```ts
import type { AiMessageWithParts } from '../domain/types'
```
改成：
```ts
import type { AiMessage } from '../domain/types'
```

- [ ] **Step 2: 替换 line 16 的 prop 类型**

把：
```ts
type: Array as PropType<AiMessageWithParts[]>,
```
改成：
```ts
type: Array as PropType<AiMessage[]>,
```

- [ ] **Step 3: 替换 line 112 的函数参数类型**

把：
```ts
function shouldShowTimeDivider(msg: AiMessageWithParts, index: number): boolean {
```
改成：
```ts
function shouldShowTimeDivider(msg: AiMessage, index: number): boolean {
```

- [ ] **Step 4: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -30
```

Expected: AiMessageList.vue 不再报错。

---

### Task 3b.5: 重写 AiMessageItem.vue

**Files:**
- Modify: `h5/src/modules/ai/components/AiMessageItem.vue`

⚠️ 这是大改。建议备份：

```bash
cp h5/src/modules/ai/components/AiMessageItem.vue h5/src/modules/ai/components/AiMessageItem.vue.bak
```

- [ ] **Step 1: 替换 script 段**

把 `<script setup lang="ts">` 整段替换：

```vue
<script setup lang="ts">
/**
 * AI 对话模块 - 单条消息组件
 */

import { computed, onBeforeUnmount, ref, watch, type PropType } from 'vue'
import type { AiMessage, Segment } from '../domain/types'
import AiBrandIcon from './AiBrandIcon.vue'
import MarkdownPart from './renderers/MarkdownPart.vue'
import HouseCardPart from './renderers/HouseCardPart.vue'
import ErrorSegment from './renderers/ErrorSegment.vue'

const props = defineProps({
  message: {
    type: Object as PropType<AiMessage>,
    required: true
  },
  isStreaming: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits<{
  regenerate: [messageId: string]
}>()

const waitingPrompts = [
  '先帮你梳理需求，再给出更贴近的建议。',
  '正在看位置、预算和房型这些条件。',
  '我会尽量把建议说得直接一点，方便你继续问。',
  '稍等一下，我在把回复整理得更清楚自然。'
]

/** 把连续的 card segments 分组成横滑 carousel */
const groupedSegments = computed(() => {
  const segments = props.message.segments || []
  const groups: Array<{ kind: 'single' | 'carousel'; segments: Segment[] }> = []
  let carousel: Segment[] = []

  for (const seg of segments) {
    if (seg.kind === 'card') {
      carousel.push(seg)
      continue
    }
    if (carousel.length > 0) {
      groups.push({ kind: 'carousel', segments: carousel })
      carousel = []
    }
    groups.push({ kind: 'single', segments: [seg] })
  }
  if (carousel.length > 0) {
    groups.push({ kind: 'carousel', segments: carousel })
  }
  return groups
})

const hasVisibleContent = computed(() => {
  return props.message.segments?.some((seg) => {
    if (seg.kind === 'text') return Boolean(seg.content?.trim())
    return true
  }) || false
})

const showActions = computed(() => {
  return props.message.role === 'ai'
      && props.message.status === 'done'
      && !props.isStreaming
})

const showPendingReply = computed(() => {
  return props.message.role === 'ai'
      && props.message.status === 'streaming'
      && !hasVisibleContent.value
})

const showStreamingHint = computed(() => {
  return props.message.role === 'ai'
      && props.message.status === 'streaming'
      && hasVisibleContent.value
})

const streamingLabel = computed(() => {
  return hasVisibleContent.value ? '继续补充细节中' : '正在整理回复'
})

const waitingPromptIndex = ref(0)
const isWarmupStage = ref(true)
let waitingPromptTimer: ReturnType<typeof setInterval> | null = null
let waitingWarmupTimer: ReturnType<typeof setTimeout> | null = null

function clearWaitingTimers() {
  if (waitingPromptTimer) { clearInterval(waitingPromptTimer); waitingPromptTimer = null }
  if (waitingWarmupTimer) { clearTimeout(waitingWarmupTimer); waitingWarmupTimer = null }
}

const activeWaitingPrompt = computed(() => waitingPrompts[waitingPromptIndex.value] || waitingPrompts[0])

watch(showPendingReply, (waiting) => {
  clearWaitingTimers()
  if (!waiting) {
    isWarmupStage.value = true
    waitingPromptIndex.value = 0
    return
  }
  isWarmupStage.value = true
  waitingPromptIndex.value = 0
  waitingWarmupTimer = setTimeout(() => { isWarmupStage.value = false }, 900)
  waitingPromptTimer = setInterval(() => {
    waitingPromptIndex.value = (waitingPromptIndex.value + 1) % waitingPrompts.length
  }, 2400)
}, { immediate: true })

onBeforeUnmount(() => clearWaitingTimers())

async function copyMessage() {
  // 仅拼接 text segments
  const text = props.message.segments
      .filter((s): s is Extract<Segment, { kind: 'text' }> => s.kind === 'text')
      .map(s => s.content)
      .join('\n')
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.cssText = 'position:fixed;opacity:0'
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
  }
}

function handleRegenerate() {
  emit('regenerate', props.message.id)
}
</script>
```

- [ ] **Step 2: 替换 template 段**

把 `<template>` 整段替换：

```vue
<template>
  <div :class="['ai-message-item', message.role, { 'is-streaming': isStreaming }]">
    <div class="message-avatar">
      <div v-if="message.role === 'ai'" class="avatar-chip ai-avatar">
        <AiBrandIcon />
      </div>
      <div v-else class="avatar-chip user-avatar">我</div>
    </div>

    <div class="message-main">
      <div v-if="message.role === 'ai'" class="message-content-wrapper">
        <!-- streaming 等待气泡 -->
        <div v-if="showPendingReply" class="message-bubble ai-bubble waiting-bubble">
          <div class="waiting-badge-row">
            <span class="waiting-badge">小寓管家</span>
            <span class="waiting-status">{{ isWarmupStage ? '已收到需求' : '整理回复中' }}</span>
          </div>
          <div class="waiting-copy">
            <transition name="fade-fast" mode="out-in">
              <p :key="activeWaitingPrompt" class="waiting-text">{{ activeWaitingPrompt }}</p>
            </transition>
            <div class="waiting-dots" aria-hidden="true">
              <span></span><span></span><span></span>
            </div>
          </div>
          <div class="waiting-lines">
            <span class="waiting-line ai-skeleton waiting-line-strong"></span>
            <span class="waiting-line ai-skeleton"></span>
            <span v-if="!isWarmupStage" class="waiting-line ai-skeleton waiting-line-soft"></span>
          </div>
        </div>

        <!-- segments 时间线渲染 -->
        <template v-else>
          <template v-for="(group, gi) in groupedSegments" :key="gi">
            <div v-if="group.kind === 'carousel'" class="house-carousel">
              <div class="carousel-track">
                <HouseCardPart
                    v-for="(s, i) in group.segments"
                    :key="i"
                    :segment="s"
                    class="carousel-card"
                />
              </div>
            </div>
            <template v-else>
              <div v-if="group.segments[0].kind === 'text'" class="message-bubble ai-bubble">
                <MarkdownPart :segment="group.segments[0]" />
              </div>
              <ErrorSegment
                  v-else-if="group.segments[0].kind === 'error'"
                  :segment="group.segments[0]"
              />
            </template>
          </template>

          <!-- message 级 actions：始终在所有 segment 之后 -->
          <div v-if="showActions" class="message-actions">
            <button type="button" class="message-action-btn" @click="copyMessage">复制</button>
            <button type="button" class="message-action-btn" @click="handleRegenerate">重新生成</button>
          </div>
        </template>

        <div v-if="showStreamingHint" class="streaming-hint">
          <span class="streaming-wave" aria-hidden="true">
            <span></span><span></span><span></span>
          </span>
          <span>{{ streamingLabel }}</span>
        </div>
      </div>

      <div v-else class="message-bubble user-bubble">
        {{ message.content }}
      </div>
    </div>
  </div>
</template>
```

- [ ] **Step 3: `<style>` 段保持不变**

样式部分不动；如有引用 `.bubble-section / .content-group / .part-container / .attachment-wrapper / .bubble-part / .attachment-part` 等旧 CSS class，可保留（不影响渲染）或后续清理。

- [ ] **Step 4: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -30
```

Expected: AiMessageItem 不再贡献错误。

- [ ] **Step 5: 删除备份**

```bash
rm h5/src/modules/ai/components/AiMessageItem.vue.bak
```

---

### Task 3b.6: 改造 AiChatShell.vue streamingProgressKey

**Files:**
- Modify: `h5/src/modules/ai/components/AiChatShell.vue`

- [ ] **Step 1: 找到 streamingProgressKey 计算段**

```bash
sed -n '70,100p' h5/src/modules/ai/components/AiChatShell.vue
```

定位 line 77-94 的 `partsKey` 派生逻辑。

- [ ] **Step 2: 替换为 segments 派生**

把：
```ts
const partsKey = message.parts.map((part) => {
    // ... 各种 part 类型分支
}).join('|')
return `${message.id}:${message.status}:${message.parts.length}:${partsKey}`
```

改成：
```ts
const segKey = message.segments.map((seg) => {
    if (seg.kind === 'text')  return `t:${seg.content.length}`
    if (seg.kind === 'card')  return `c:${(seg.data as any).houseId ?? ''}`
    if (seg.kind === 'error') return `e:${seg.message.length}`
    return 'u'
}).join('|')
return `${message.id}:${message.status}:${message.segments.length}:${segKey}`
```

- [ ] **Step 3: 检查是否还有 `message.parts` 残留引用**

```bash
grep -n "message\.parts" h5/src/modules/ai/components/AiChatShell.vue
```

Expected: 无输出。如果还有，按上面模式替换。

- [ ] **Step 4: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -20
```

Expected: AiChatShell 不再报错。

---

### Task 3b.7: 删除 3 个废弃渲染器

**Files:**
- Delete: `h5/src/modules/ai/components/renderers/UnknownPart.vue`
- Delete: `h5/src/modules/ai/components/renderers/ActionButtonsPart.vue`
- Delete: `h5/src/modules/ai/components/renderers/CitationListPart.vue`

- [ ] **Step 1: 确认无引用**

```bash
grep -rn "UnknownPart\|ActionButtonsPart\|CitationListPart" h5/src/ | grep -v "\.bak\|node_modules"
```

Expected: 仅看到 `components/index.ts` 与 `modules/ai/index.ts` 中的 export（这两个文件 Phase 3c 处理）。

- [ ] **Step 2: 删除文件**

```bash
rm h5/src/modules/ai/components/renderers/UnknownPart.vue
rm h5/src/modules/ai/components/renderers/ActionButtonsPart.vue
rm h5/src/modules/ai/components/renderers/CitationListPart.vue
```

- [ ] **Step 3: tsc 验证**

```bash
cd h5
npx vue-tsc --noEmit 2>&1 | head -20
```

Expected: 仅 `index.ts` 还有错误（Phase 3c 处理）。

---

### Task 3b.8: 提交 Phase 3b

- [ ] **Step 1: 检查改动**

```bash
git status
```

- [ ] **Step 2: 提交**

```bash
git add h5/src/modules/ai/components/
git commit -m "$(cat <<'EOF'
refactor(ai-h5): renderers + AiMessageItem switch to segments

- MarkdownPart.vue / HouseCardPart.vue: prop type part → segment (file names preserved)
- ErrorSegment.vue: new file for error timeline entries
- AiMessageList.vue: AiMessageWithParts → AiMessage typing fix (P22)
- AiMessageItem.vue: rebuilt around groupedSegments; actions hoisted to message
  level (P19); copy now joins text segments only
- AiChatShell.vue: streamingProgressKey derives from segments
- Delete UnknownPart.vue, ActionButtonsPart.vue, CitationListPart.vue (协议未保留)
EOF
)"
```

**Rollback if needed:** `git revert HEAD`。

---

## Phase 3c: Frontend Exports Cleanup (1 commit) ✅ COMPLETED — commit `034ce1e`

**目标：** 修剪 module 出口，移除已删除的类型/组件 export。

### Task 3c.1: 清理 components/index.ts

**Files:**
- Modify: `h5/src/modules/ai/components/index.ts`

- [ ] **Step 1: 整体替换**

写入：

```ts
/**
 * AI 对话模块 - 组件导出
 *
 * @module ai/components
 */

export { default as AiChatShell } from './AiChatShell.vue'
export { default as AiChatHeader } from './AiChatHeader.vue'
export { default as AiMessageList } from './AiMessageList.vue'
export { default as AiMessageItem } from './AiMessageItem.vue'
export { default as AiComposer } from './AiComposer.vue'
export { default as AiSessionDrawer } from './AiSessionDrawer.vue'
export { default as AiWelcomeScreen } from './AiWelcomeScreen.vue'
export { default as AiScrollToBottom } from './AiScrollToBottom.vue'

// 渲染器（保留文件名，删除已废弃的）
export { default as MarkdownPart } from './renderers/MarkdownPart.vue'
export { default as HouseCardPart } from './renderers/HouseCardPart.vue'
export { default as ErrorSegment } from './renderers/ErrorSegment.vue'
```

---

### Task 3c.2: 清理 modules/ai/index.ts

**Files:**
- Modify: `h5/src/modules/ai/index.ts`

- [ ] **Step 1: 整体替换**

写入：

```ts
/**
 * AI 对话模块
 *
 * @module ai
 */

// Domain - 类型定义
export type {
  StreamPhase,
  AiSession,
  AiMessage,
  Segment,
  HouseCardData,
  AiStreamEvent,
  StreamState,
  HistoryState,
  SessionListResponse,
  HistoryMessageResponse,
  MessageStatus,
  MessageRole
} from './domain/types'

// Domain - 工具函数
export {
  applyStreamEvent,
  generateId,
  createEmptyAiMessage
} from './domain/applyStreamEvent'

// Infrastructure
export {
  createSseClient,
  type SseClient,
  type SseClientOptions
} from './infra/sseClient'

export {
  renderMarkdown,
  safeMarkdownToHtml,
  balanceFences,
  escapeHtml
} from './infra/markdown'

export {
  createAiSession,
  fetchAiSessions,
  listAiSessions,
  fetchAiSessionMessages,
  listAiSessionMessages,
  updateAiSessionTitle,
  deleteAiSession,
  aiChat
} from './infra/aiRepository'

// Composables
export {
  useAiScroll,
  type UseAiScrollOptions,
  type UseAiScrollReturn
} from './composables/useAiScroll'

export {
  useViewportKeyboard,
  type UseViewportKeyboardReturn,
  isVisualViewportSupported,
  isDvhSupported
} from './composables/useViewportKeyboard'

// Store
export { useAiChatStore } from './stores/useAiChatStore'
export type { AiChatStore } from './stores/useAiChatStore'

// Components
export {
  AiChatShell,
  AiChatHeader,
  AiMessageList,
  AiMessageItem,
  AiComposer,
  AiSessionDrawer,
  AiWelcomeScreen,
  AiScrollToBottom,
  MarkdownPart,
  HouseCardPart,
  ErrorSegment
} from './components'
```

---

### Task 3c.3: 全量 build 验证

**Files:**
- N/A（验证）

- [ ] **Step 1: tsc 全量检查**

```bash
cd h5
npx vue-tsc --noEmit
```

Expected: 完全通过（exit code 0）。如果还有错误，逐一定位并修复——错误大概率出现在使用 `MarkdownPart / HouseCardPart` 旧 prop 类型的地方。

- [ ] **Step 2: vite 全量 build**

```bash
npm run build
```

Expected: BUILD SUCCESS。

---

### Task 3c.4: 提交 Phase 3c

- [ ] **Step 1: 检查改动**

```bash
git status
```

- [ ] **Step 2: 提交**

```bash
git add h5/src/modules/ai/components/index.ts h5/src/modules/ai/index.ts
git commit -m "$(cat <<'EOF'
refactor(ai-h5): module exports cleanup

- components/index.ts: drop UnknownPart, ActionButtonsPart, CitationListPart;
  add ErrorSegment
- modules/ai/index.ts: drop AiMessageWithParts, AiPart family, createEmptyPart,
  mergePartData, createMarkdownPipeline; add Segment, HouseCardData,
  AiStreamEvent, renderMarkdown, balanceFences, ErrorSegment

Full vue-tsc + npm run build pass.
EOF
)"
```

**Rollback if needed:** `git revert HEAD`。

---

## Phase 4: End-to-End Acceptance (no commit)

**目标：** 跑完所有验收清单；记录实际行为；修复发现的 bug。

### Task 4.1: 启动后端 + 前端

- [ ] **Step 1: 启动后端**

```bash
cd backend
./mvnw spring-boot:run
```

等待 "Started Application"。

- [ ] **Step 2: 启动前端 dev server**

新终端：
```bash
cd h5
npm run dev
```

等待 vite ready。

---

### Task 4.2: 后端验收（spec §4.10）

逐条勾选 + 记录：

- [ ] /ai/stream/v2 + 合法 token → 流式输出正常
- [ ] /ai/stream/v2 + 无 token → HTTP 401 + JSON body（curl 验证）
- [ ] /ai/stream/v2 + 过期 token → HTTP 401
- [ ] LLM 流中途异常 → emit error 事件，emitter 关闭，前端立即收到错误
   - 测试方法：临时修改 application.yml 把 `spring.ai.openai.api-key` 改成无效值，发起对话
- [ ] 客户端断连 → sender.text() 立即返回 false，takeUntil 取消订阅
   - 测试方法：发起对话，立即关闭浏览器；后端日志应有 "client disconnected" debug 行
- [ ] 多卡片 Tool 触发 → 卡片在 done 之前实时穿插出现
   - 测试方法："帮我找朝阳区两室一厅5000以内的房子"，观察卡片到达时序
- [ ] 连续 5 次问答 → SaInterceptor 在 REQUEST 正常工作，ASYNC 短路无报错
- [ ] /ai/stream（v1 端点）→ 404
   - `curl -i -X POST http://localhost:8080/ai/stream -H "Authorization: Bearer xxx" -d '{}'`
- [ ] 历史卡片持久化 → done() 后异步写入 Redis，前端切换会话能还原
   - 测试方法：发"帮我找房"得到卡片 → 切到别的会话 → 切回 → 卡片应仍在

---

### Task 4.3: 前端验收（spec §5.11）

逐条勾选 + 记录：

- [ ] 流式输出 → 文字逐 chunk 增长，卡片到达瞬间渲染
- [ ] LLM 写代码块流式过程 → 不闪烁
   - 测试方法：让 AI 写一段 Python 代码，观察是否有视觉跳动
- [ ] 大于 2KB 的文本 → 降级为转义纯文本，不影响渲染
   - 测试方法：让 AI 输出长篇内容（>2000 字）
- [ ] HTTP 401 → 提示"登录已失效，请重新登录"，触发跳转登录页
   - 测试方法：F12 删除 localStorage 中 token，发起对话
- [ ] HTTP 5xx / 网络中断 → 错误 segment 显示
   - 测试方法：发起对话过程中，浏览器 devtools → Network → Offline
- [ ] error 事件后 reader EOF → status 保持 'error'，不被 done 覆盖
- [ ] 历史消息切换会话 → 文字 + 卡片正常还原
- [ ] 重新生成 → 旧 AI 消息删除，新 AI 流式启动；不重复创建用户消息
   - 测试方法：点 AI 消息下方"重新生成"按钮
- [ ] 切换会话/取消流式 → 占位消息正确清理
- [ ] 多卡片 → 横滑 carousel 工作正常
- [ ] 复制按钮 → 正确拼接所有 text segment 内容
- [ ] 操作按钮 → 在所有 segment 之后展示

---

### Task 4.4: 关闭 + 总结

- [ ] **Step 1: 记录验收结果**

把验收过程中发现的任何问题列在本 plan 的 "Phase 4 - Issues Found" 章节（如果有）。

- [ ] **Step 2: 关闭服务**

```
# 后端: Ctrl+C
# 前端: Ctrl+C
```

- [ ] **Step 3: 整体 git log**

```bash
git log --oneline feature/ai-sse-emitter-refactor ^main 2>/dev/null
```

Expected: 7-8 个原子 commit（Phase 0 + Phase 1 + Phase 2 (1-3 commits) + Phase 3 (3 commits)）。

---

## Final Steps

### Task F.1: Squash + Merge（可选）

- [ ] **Step 1: 切回 main 分支验证**

```bash
git checkout main
git pull
```

- [ ] **Step 2: Squash merge feature 分支**

```bash
git merge --squash feature/ai-sse-emitter-refactor
git commit -m "$(cat <<'EOF'
feat(ai): migrate AI chat to SseEmitter + Java 21 virtual threads

Major refactor unifying SSE protocol, simplifying Tool Calling, and removing
Reactor complexity from the AI chat module.

Backend:
- JDK 17 → 21 (virtual threads)
- Flux<String> → SseEmitter for /ai/stream/v2
- Single SSE event protocol: {messageId, type, data, ts}
- Tool cards interleaved with text in real-time (was tail batch)
- SaInterceptorAsyncGuard: DispatcherType + SSE-path dual guard
- Real HTTP 401 for SSE endpoints (was 200 + code=401)
- Delete v1 /ai/stream endpoint

Frontend:
- Segments timeline replaces parts/partIds aggregation
- 4-case reducer (was 6-case state machine)
- Markdown 2KB threshold + balanceFences fence balancing
- Stable local id + backendMessageId (no more swap)
- Shared notifyAuthInvalid() helper for axios + SSE 401 handling
- Delete UnknownPart, ActionButtonsPart, CitationListPart

22 design patches registered; full spec at
docs/superpowers/specs/2026-05-03-ai-chat-sse-refactor-design.md
EOF
)"
```

⚠️ **此步骤需要用户授权**——仅在用户明确说"merge"时执行。

---

## Phase 4 - Issues Found（实施时填写）

[ ] 在此记录验收过程中发现的具体问题、原因、修复 commit 与最终状态。
