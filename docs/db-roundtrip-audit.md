# 数据库往返性能问题排查与改造方案

> **背景**：远程 DB RTT ≈ 68ms，每次额外查询都会被放大成用户感知延迟
> **扫描范围**：`backend/src/main/java/com/snowvictor/renthousebackend/modules/`（12 模块、35 个 ServiceImpl）
> **扫描时间**：2026-05-08

---

## 一、影响测算

| 串行查询数 | 纯 RTT 等待 |
|---|---|
| 3 | 204 ms |
| 5 | 340 ms |
| 10 | 680 ms |
| 50 | 3.4 s |
| 500 | 34 s |

凡是查询次数随集合大小线性增长的代码，在远程库下都会变成事故现场。

---

## 二、问题清单

### 🔴 Critical（>20 次 / 不受控）

#### P-C1 `RentBillServiceImpl.markOverdueBatch` `:391-427`
- **问题**：循环逐条 `agreementMapper.selectById(bill.getAgreementId())` 校验合同状态
- **批量大小**：调用方控制，最大 500
- **估算**：1 list + 500 select + 1 update = **502 次 → ~34 s**
- **触发**：XXL-JOB 定时任务

```java
for (RentBill bill : overdueBills) {
    Agreement agreement = agreementMapper.selectById(bill.getAgreementId()); // ← 每条都查
    if (agreement != null && agreement.getStatus() == AgreementStatusEnum.EFFECTIVE) {
        billIds.add(bill.getId());
    }
}
```

#### P-C2 `AppointmentServiceImpl.markExpiredAppointmentsBatch` `:593-636`
- **问题**：循环调用 `autoCancelAppointment(id)` 与 `markNoShow(id)`，每次内部又是 select + update + 2 通知 insert
- **估算**：500 × 4 + 2 list ≈ **2002 次 → ~136 s**
- **触发**：XXL-JOB 定时任务

```java
for (Long id : toCancelIds) {
    if (autoCancelAppointment(id, "...")) count++;   // 内部 select+update+2 insert
}
for (Long id : toNoShowIds) {
    if (markNoShow(id, "...")) count++;              // 同上
}
```

#### P-C3 `AppointmentServiceImpl.cancelAppointmentsByHouseRented` `:648-700`
- **问题**：在用户**同步**路径（`landlordSign` 签约成功后）逐条 `lambdaUpdate`，外加一次本可避免的 `getById(houseId)`
- **估算**：5–30 条预约 → 6–31 次 → 0.4–2 s 用户感知延迟
- **触发**：房东签约请求

```java
for (Appointment appointment : appointmentsToCancel) {
    boolean success = this.lambdaUpdate()
            .eq(Appointment::getId, appointment.getId())
            ...
            .update();   // ← 每条一次
}
House house = houseService.getById(houseId);  // ← 又查一次（已知 houseId）
```

---

### 🟠 High（5–20 次）

#### P-H1 `AgreementServiceImpl.voidExpiredAgreementsBatch` `:485-515`
- **问题**：与 P-C1/P-C2 同源 — 列出 ID 后逐条调 `voidExpiredAgreement(id)`，每次 getById + update + 2 insert
- **估算**：500 × 4 + 1 list ≈ **2001 次**
- **触发**：XXL-JOB 定时任务

#### P-H2 `HouseCommandServiceImpl.bindHouseImages` `:391-409`
- **问题**：发布/编辑房源时 `for(url) fileDetailService.getFileDetailByUrl(url)`，且 `getFileDetailByUrl` 自身又是 1–2 次查询（先 URL 精匹配，再文件名匹配）
- **估算**：10 张图 × 2 = **20 次 → 1.36 s** 加在发布动作上
- **触发**：发布房源 / 编辑房源（用户路径）

```java
for (String url : urls) {
    FileDetail fileDetail = fileDetailService.getFileDetailByUrl(url); // ← 1~2 次/张
    if (fileDetail != null) fileIds.add(fileDetail.getId());
}
```

#### P-H3 `HouseServiceImpl.bindHouseImages` `:697-715`
- **问题**：与 P-H2 完全同形，**重复实现**（一份是遗留代码）
- **建议**：合并去重 + 一并改造

#### P-H4 `RepairOrderServiceImpl.collectRepairImageFileIds` `:182-200` / `markOrderImagesToDelete` `:581-605`
- **问题**：报修提交、拒绝、取消时的图片循环查询
- **估算**：≤3 张 × 2 = 6 次/请求

#### P-H5 `IncomeServiceImpl` 收益统计四方法 `:52-129` / `:206-285` / `:288-333` / `:336-459`
- **问题**：不是 N+1，但 `paymentRecordMapper.selectList(payeeId+status)` **没有日期边界**，全表过滤后在内存切片
- **估算**：当数据增长，查询时间 + 网络传输都会线性恶化
- **触发**：每次房东/平台收益概览面板

```java
// 没有日期范围，全部捞回来再 stream filter
List<PaymentRecord> allPaidRecords = paymentRecordMapper.selectList(paidWrapper);
BigDecimal totalIncome = allPaidRecords.stream().map(...).reduce(...);
```

---

### 🟡 Medium（高频路径上的 2–5 次串行）

| 编号 | 位置 | 串行查询数 | 单次 RTT | 频率 |
|---|---|---|---|---|
| P-M1 | `ChatMessageServiceImpl.send` `:156` | 5 | **340 ms** | 每发一条消息 |
| P-M2 | `ChatMessageServiceImpl.readSession` `:38` | 4 | 272 ms | 每次进入会话 |
| P-M3 | `AgreementQueryServiceImpl.getAgreementDetail` `:139` | 4 | 272 ms | 每次打开合同详情 |
| P-M4 | `AgreementQueryServiceImpl.exportAgreement` `:187` | 4 | 272 ms | 导出合同 |
| P-M5 | `RentBillQueryServiceImpl.adminDetail` `:142` | 3 | 204 ms | 后台账单详情 |
| P-M6 | `DashboardServiceImpl.getStatistics` `:51` | 5 独立聚合 | 340 ms | 后台首页 |
| P-M7 | `DashboardServiceImpl.getRecentTrend` `:124` | 3 | 204 ms | 后台首页 |
| P-M8 | `SysMessageServiceImpl.getUnreadCount` `:59` | 3 | 204 ms | **UI 轮询**（数秒一次） |
| P-M9 | `UserProfileServiceImpl.getProfile` `:40` | 1（无缓存） | 68 ms | **每个鉴权请求** |

---

## 三、通用改造模式

### 模式 A：批量查 + Map 装配（替代循环 selectById）
```java
// 改前
for (X x : list) {
    Y y = mapper.selectById(x.getYId());
    x.setY(y);
}

// 改后
List<Long> ids = list.stream().map(X::getYId).distinct().toList();
Map<Long, Y> map = mapper.selectBatchIds(ids).stream()
        .collect(Collectors.toMap(Y::getId, Function.identity()));
list.forEach(x -> x.setY(map.get(x.getYId())));
```

### 模式 B：批量 UPDATE（替代循环 update）
```java
// 改前
for (X x : list) {
    this.lambdaUpdate().eq(X::getId, x.getId()).set(X::getStatus, S2).update();
}

// 改后
List<Long> ids = list.stream().map(X::getId).toList();
this.lambdaUpdate()
        .in(X::getId, ids)
        .in(X::getStatus, S0, S1)        // 并发安全约束
        .set(X::getStatus, S2)
        .update();
```
> 需要"实际更新成功"的精确 ID 时：先 `select for update` 锁定再 update；或在 update 前后用 `select id where status in (...)` 做差分。

### 模式 C：批量 INSERT
```yaml
# application.yml
spring:
  datasource:
    url: jdbc:mysql://...?rewriteBatchedStatements=true
```
```java
service.saveBatch(list, 500);  // 一次 prepared statement 多 values
```

### 模式 D：JOIN 一查到底（替代多次 getById）
```xml
<!-- AgreementMapper.xml -->
<select id="selectDetailWithRelations" resultMap="agreementDetailVO">
    SELECT a.*, h.title AS house_title, h.address AS house_address,
           lu.real_name AS landlord_name, lu.mobile AS landlord_mobile,
           tu.real_name AS tenant_name, tu.mobile AS tenant_mobile
    FROM agreement a
    LEFT JOIN house h     ON h.id  = a.house_id
    LEFT JOIN sys_user lu ON lu.id = a.landlord_id
    LEFT JOIN sys_user tu ON tu.id = a.tenant_id
    WHERE a.id = #{id}
</select>
```

### 模式 E：CompletableFuture 并行（替代独立串行查询）
```java
// 适用"互相独立、查询数固定"的聚合场景
CompletableFuture<Long> u = CompletableFuture.supplyAsync(() -> mapper.countUsers(),     pool);
CompletableFuture<Long> h = CompletableFuture.supplyAsync(() -> mapper.countHouses(),    pool);
CompletableFuture<Long> a = CompletableFuture.supplyAsync(() -> mapper.countAgreements(),pool);
CompletableFuture.allOf(u, h, a).join();
// 5 次串行 340ms → max(5) ≈ 68ms
```

### 模式 F：Caffeine 本地缓存（替代每请求查询）
```java
@Bean
public CacheManager caffeineCacheManager() {
    CaffeineCacheManager mgr = new CaffeineCacheManager(
            "userProfile", "unreadCount", "chatSession", "fileDetailByUrl");
    mgr.setCaffeine(Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofMinutes(5)));
    return mgr;
}

@Cacheable(value = "userProfile", key = "#userId")
public UserProfileVO getProfile(Long userId) { ... }

@CacheEvict(value = "userProfile", key = "#userId")
public void updateProfile(...) { ... }
```

---

## 四、各问题改造方案

### S-C1 修 `markOverdueBatch`

```java
public int markOverdueBatch(int batchSize) {
    List<RentBill> overdueBills = this.lambdaQuery()
            .eq(RentBill::getStatus, BillStatusEnum.WAIT_PAY)
            .lt(RentBill::getDueDate, LocalDate.now())
            .last("LIMIT " + batchSize)
            .list();
    if (overdueBills.isEmpty()) return 0;

    // 1) 批量取合同（去重 ID）
    Set<Long> agreementIds = overdueBills.stream()
            .map(RentBill::getAgreementId).collect(Collectors.toSet());
    Map<Long, Agreement> agreementMap = agreementMapper
            .selectBatchIds(agreementIds).stream()
            .collect(Collectors.toMap(Agreement::getId, Function.identity()));

    // 2) 内存过滤
    List<Long> validBillIds = overdueBills.stream()
            .filter(b -> {
                Agreement a = agreementMap.get(b.getAgreementId());
                return a != null && a.getStatus() == AgreementStatusEnum.EFFECTIVE;
            })
            .map(RentBill::getId).toList();
    if (validBillIds.isEmpty()) return 0;

    // 3) 批量更新
    this.lambdaUpdate()
            .in(RentBill::getId, validBillIds)
            .set(RentBill::getStatus, BillStatusEnum.OVERDUE)
            .update();
    return validBillIds.size();
}
```
**收益**：502 次 → **3 次**（list + selectBatchIds + update），34 s → ~200 ms

### S-C2 修 `markExpiredAppointmentsBatch`

抽公共方法 `batchCancelByCondition(srcStatus, dstStatus, reason, batchSize)`：

```java
private int batchCancelByCondition(AppointmentStatusEnum src, AppointmentStatusEnum dst,
                                   String reason, int batchSize) {
    // 1) 一次取出全部目标记录（包含发通知所需字段）
    List<Appointment> targets = this.lambdaQuery()
            .select(Appointment::getId, Appointment::getUserId, Appointment::getHouseId)
            .eq(Appointment::getIsDeleted, (byte) 0)
            .eq(Appointment::getStatus, src)
            .lt(src == AppointmentStatusEnum.WAIT_CONFIRM
                    ? Appointment::getAppointStart : Appointment::getAppointEnd, LocalDateTime.now())
            .last("LIMIT " + batchSize)
            .list();
    if (targets.isEmpty()) return 0;

    List<Long> ids = targets.stream().map(Appointment::getId).toList();

    // 2) 批量更新（一条 SQL，保留并发安全约束）
    this.lambdaUpdate()
            .in(Appointment::getId, ids)
            .eq(Appointment::getStatus, src)
            .set(Appointment::getStatus, dst)
            .set(Appointment::getCancelReason, reason)
            .update();

    // 3) 批量插通知
    List<SysMessage> notifications = targets.stream()
            .map(t -> buildNotification(t, dst, reason))
            .toList();
    sysMessageService.saveBatch(notifications);
    return ids.size();
}
```
**收益**：2002 次 → **5–6 次**（2 list + 2 update + 2 saveBatch），136 s → < 500 ms

### S-C3 修 `cancelAppointmentsByHouseRented`

```java
public int cancelAppointmentsByHouseRented(Long houseId, String reason, byte operatorType) {
    if (houseId == null) return 0;

    // 1) 一次取目标
    List<Appointment> targets = this.lambdaQuery()
            .eq(Appointment::getHouseId, houseId)
            .eq(Appointment::getIsDeleted, (byte) 0)
            .in(Appointment::getStatus,
                    AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
            .list();
    if (targets.isEmpty()) return 0;

    // 2) 一条 SQL 批量更新
    List<Long> ids = targets.stream().map(Appointment::getId).toList();
    int affected = baseMapper.update(null,
            Wrappers.<Appointment>lambdaUpdate()
                    .in(Appointment::getId, ids)
                    .in(Appointment::getStatus,
                            AppointmentStatusEnum.WAIT_CONFIRM, AppointmentStatusEnum.CONFIRMED)
                    .set(Appointment::getStatus, AppointmentStatusEnum.CANCELLED)
                    .set(Appointment::getCancelReason, reason)
                    .set(Appointment::getCancelBy, operatorType));

    if (affected > 0) {
        // 3) 批量发通知（建议把 houseTitle 由调用方传入，进一步省掉 getById）
        House house = houseService.getById(houseId);
        String houseTitle = house != null ? house.getTitle() : "房源";
        List<SysMessage> msgs = targets.stream()
                .map(t -> buildAppointmentRentedMsg(t, houseTitle))
                .toList();
        sysMessageService.saveBatch(msgs);
    }
    return affected;
}
```
**收益**：6–31 次 → **3–4 次**（list + update + getById + saveBatch），1 s → ~200 ms
**注意**：失去"逐条返回成功 ID"的能力。本场景的"实际取消"语义近似 = "原状态在目标集合内的 ID"，对通知发送足够；如有更强一致性需求，先 `select for update` 再 update。

### S-H1 修 `voidExpiredAgreementsBatch`
完全套用 S-C2 模式。

### S-H2 / S-H3 修图片绑定（去重 + 批量）
**第一步**：在 `FileDetailService` 增加批量方法：
```java
List<FileDetail> getFileDetailsByUrls(Collection<String> urls);
```
实现：
```java
@Override
public List<FileDetail> getFileDetailsByUrls(Collection<String> urls) {
    if (urls == null || urls.isEmpty()) return List.of();
    // 一次 IN：URL 精匹配
    List<FileDetail> direct = baseMapper.selectList(
            new LambdaQueryWrapper<FileDetail>().in(FileDetail::getUrl, urls));
    // 兜底：未命中的走文件名匹配（仍然 IN）
    Set<String> hit = direct.stream().map(FileDetail::getUrl).collect(Collectors.toSet());
    List<String> miss = urls.stream().filter(u -> !hit.contains(u)).toList();
    if (!miss.isEmpty()) {
        List<String> fileNames = miss.stream().map(this::extractFileName).toList();
        direct.addAll(baseMapper.selectList(
                new LambdaQueryWrapper<FileDetail>().in(FileDetail::getFilename, fileNames)));
    }
    return direct;
}
```
**第二步**：替换循环调用：
```java
private void bindHouseImages(Long houseId, List<String> urls) {
    if (urls == null || urls.isEmpty()) return;
    List<String> fileIds = fileDetailService.getFileDetailsByUrls(urls).stream()
            .map(FileDetail::getId).toList();
    if (!fileIds.isEmpty()) {
        fileUploadService.bindFiles(fileIds, String.valueOf(houseId), "HOUSE");
    }
}
```
**第三步**：删除 `HouseServiceImpl.bindHouseImages`（重复实现）。
**收益**：10 张图 20 次 → **1–2 次**，1.36 s → ~70 ms。

### S-H4 修报修图片循环
同 S-H2，复用 `getFileDetailsByUrls`。

### S-H5 修 `IncomeServiceImpl` 全表扫描
**思路 1**：聚合下推到 SQL，一次拿 today/yesterday/month/total。
```sql
SELECT
  SUM(CASE WHEN pay_time BETWEEN :todayStart     AND :todayEnd     THEN pay_amount ELSE 0 END) AS today_income,
  SUM(CASE WHEN pay_time BETWEEN :yesterdayStart AND :yesterdayEnd THEN pay_amount ELSE 0 END) AS yesterday_income,
  SUM(CASE WHEN pay_time BETWEEN :monthStart     AND :monthEnd     THEN pay_amount ELSE 0 END) AS month_income,
  SUM(CASE WHEN pay_time BETWEEN :monthStart     AND :monthEnd     THEN 1          ELSE 0 END) AS month_count,
  SUM(pay_amount) AS total_income
FROM payment_record
WHERE payee_id = :landlordId AND status = 1
  AND pay_time >= :totalSince  -- 业务上限：例如近 2 年
```
**思路 2**：`monthlyStats / trend` 类用 `GROUP BY DATE_FORMAT(pay_time,'%Y-%m')` 让 DB 直接出柱状数据。
**收益**：1 次 SQL；数据量增长后稳定不退化。

---

### S-M1 修 `ChatMessageServiceImpl.send`（高频热路径，优先级最高）

```java
public SendMessageVO send(SendMessageDTO dto) {
    Long me = StpUtil.getLoginIdAsLong();

    // 1) 会话校验：Caffeine 缓存（TTL 30s，发消息时不主动失效）
    ChatSession session = chatSessionCache.get(dto.getSessionId(),
            chatSessionService::getById);
    if (session == null || session.getIsDeleted() == 1) throw ...;

    // 2) 插消息（无法省，1 次 RTT）
    this.save(msg);

    // 3) 把"updateById + 增量未读"两次 update 合成一条自定义 SQL
    chatSessionMapper.applyMessageDelta(
            session.getId(), msg.getId(), digest, me, msg.getCreateTime(), amTenant);

    // 4) WS 推送：送达后用线程池异步标记 serverStatus=2，不计入主路径 RTT
    boolean delivered = wsPushService.pushToUser(toUserId, "CHAT_MESSAGE", wsMessage);
    if (delivered) {
        executor.execute(() -> chatMessageMapper.markDelivered(msg.getId()));
    }
    return toVO(msg, false);
}
```
自定义 mapper SQL：
```xml
<update id="applyMessageDelta">
    UPDATE chat_session
    SET last_msg_id        = #{lastMsgId},
        last_msg_content   = #{digest},
        last_msg_sender_id = #{senderId},
        last_msg_time      = #{time},
        status             = 1,
        <choose>
          <when test="amTenant">
            landlord_deleted      = 0,
            landlord_unread_count = landlord_unread_count + 1
          </when>
          <otherwise>
            tenant_deleted        = 0,
            tenant_unread_count   = tenant_unread_count + 1
          </otherwise>
        </choose>
    WHERE id = #{sessionId}
</update>
```
**收益**：5 次 RTT → **2 次**（save + 合并 update），340 ms → ~136 ms。

### S-M2 修 `ChatMessageServiceImpl.readSession`
合并多次 update：会话清未读 + 消息批量已读用一条 update（`status` 与 `unread_count` 同 SQL set 0）。

### S-M3 / S-M4 修 `getAgreementDetail` / `exportAgreement`
两种方案二选一：
- **A（推荐）**：自定义 `AgreementMapper.selectDetailWithRelations(id)` —— 一条 LEFT JOIN，4 次 → 1 次
- **B**：保留三段查询但用 `CompletableFuture` 并行 —— 4 次 → max(3)，约等于 1 次

### S-M5 修 `RentBillQueryServiceImpl.adminDetail`
同 S-M3：JOIN 或并行。

### S-M6 / S-M7 修 `DashboardServiceImpl`
独立聚合用 `CompletableFuture.allOf` 并行：
```java
var f1 = supplyAsync(this::countUsers,      pool);
var f2 = supplyAsync(this::countHouses,     pool);
var f3 = supplyAsync(this::countAgreements, pool);
var f4 = supplyAsync(this::statusGrouping,  pool);
var f5 = supplyAsync(this::monthlyBills,    pool);
allOf(f1, f2, f3, f4, f5).join();
```

### S-M8 修 `getUnreadCount`（UI 高频轮询）
1. Caffeine 缓存（TTL 3–5 s）
2. **更激进**：把 unread 改为 WS 推送增量 —— 不再轮询
```java
@Cacheable(value = "unreadCount", key = "#userId")
public Long getUnreadCount(Long userId) { ... }

// 发消息 / 已读回执时失效
@CacheEvict(value = "unreadCount", key = "#targetUserId")
```

### S-M9 修 `UserProfileServiceImpl.getProfile`
- Caffeine 缓存：TTL 60 s
- 更新资料时 `@CacheEvict`
- **收益**：每个鉴权请求省 68 ms

---

## 五、改造路线图

| 阶段 | 范围 | 工作量 | 收益 |
|---|---|---|---|
| **Phase 1** | P-C1 / P-C2 / P-C3 / P-H1（批量任务 + 同步路径） | 1–2 天 | 批量任务 30s+/136s → 亚秒；签约请求 -1~2s |
| **Phase 2** | P-H2 / P-H3 / P-H4（图片）+ P-H5（收益统计） | 2–3 天 | 发布房源 -1.36s；收益面板大数据下稳定 |
| **Phase 3** | P-M1（聊天）+ P-M3 / P-M4 / P-M5（详情类 JOIN） | 2–3 天 | 聊天发送 -200ms；详情 -200ms |
| **Phase 4** | P-M2 / P-M6 / P-M7（并行）+ P-M8 / P-M9（缓存） | 1–2 天 | 后台首页 -270ms；轮询接近免费 |

总计 **6–10 个工作日**，分阶段上线，逐步验证。

---

## 六、配套基建

### 6.1 SQL 观测（强烈推荐先做）
引入 [p6spy](https://github.com/p6spy/p6spy)：
- 记录每条 SQL 的执行时间、参数、调用栈
- 按接口聚合 SQL 数 + 总耗时
- 改造前后对比有数据支撑

```yaml
# application-dev.yml
decorator:
  datasource:
    p6spy:
      enable-logging: true
      logging: slf4j
```

### 6.2 缓存基建
```xml
<dependency>
    <groupId>com.github.ben-manes.caffeine</groupId>
    <artifactId>caffeine</artifactId>
</dependency>
```
建议按语义分区命名（不同 TTL 不要共用）：

| 缓存名 | TTL | 容量 | 失效时机 |
|---|---|---|---|
| `userProfile`     | 60 s | 10 k | 更新资料 |
| `chatSession`     | 30 s | 5 k  | 删/恢复会话 |
| `unreadCount`     | 5 s  | 50 k | 收/读消息 |
| `fileDetailByUrl` | 5 m  | 5 k  | 文件删除 |
| `dictByCode`      | 1 h  | 1 k  | 字典变更（已有 `@Cacheable`） |

### 6.3 HikariCP 长连接优化
```yaml
spring:
  datasource:
    hikari:
      keepalive-time:    30000     # 30s 心跳，防中间设备断连
      max-lifetime:      1800000   # 30min
      connection-timeout: 5000
      validation-timeout: 3000
```
配合远程 MySQL 的 `wait_timeout` 协调，避免空闲断开。

### 6.4 JDBC 批量写
```yaml
spring.datasource.url: jdbc:mysql://...?rewriteBatchedStatements=true&useServerPrepStmts=true&cachePrepStmts=true
```

---

## 七、风险与回归点

| 改造 | 风险点 | 验证 |
|---|---|---|
| 循环 update → IN update | 失去"逐条更新成功"的精确反馈 | 加日志；强一致场景用 `select for update` |
| 缓存 user/session | 修改后旧值短窗 | 写后 `@CacheEvict`；TTL 短 |
| `IncomeServiceImpl` SQL 化 | 聚合结果对账 | 改造期保留旧逻辑做并行计算对比 |
| 批量通知 saveBatch | 通知 Mapper 是否支持 batch | 单测 + 灰度 |
| `bindHouseImages` 去重 | 两份代码语义可能有微差 | diff + 单测先对齐 |

---

## 附录：扫描结论

- 共发现 **18 个问题**（3 Critical / 5 High / 9 Medium / 1 Low）
- 三大反模式占绝对多数：**循环单查（10 处）+ 串行 getById（4 处）+ 缺缓存（2 处）+ 全表扫（1 类 4 方法）**
- Critical 全部集中在 `appointment / bill / agreement` 三个域的批量任务，结构高度同构 → 一次改造可复用模式 B + 模式 C
