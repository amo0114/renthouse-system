# 后端架构重构任务书

> 基于 2026-03-27 代码审查报告
> 项目：rentHouse-admin-h5-backend
> 审查范围：SOLID 原则、并发控制、事务边界、安全性

---

## 一、审查发现摘要

| 维度 | 评分 | 关键问题 |
|------|------|---------|
| 单一职责 (SRP) | ⚠️ 差 | 多个服务类超过 500 行，职责混合 |
| 开闭原则 (OCP) | ⚠️ 中 | 状态转换逻辑硬编码，扩展性差 |
| 依赖倒置 (DIP) | ✅ 较好 | 服务依赖接口，但存在直接依赖实现细节 |
| 接口隔离 (ISP) | ⚠️ 中 | 接口方法过多，CQRS 拆分不彻底 |
| 安全性 | 🔴 高危 | 房源删除缺少权限校验 |
| 并发控制 | ⚠️ 中 | 分布式锁使用不一致 |
| 测试覆盖 | ⚠️ 差 | 仅 6 个测试文件 |

---

## 二、任务分解

### Phase 1: 安全漏洞修复 (P0 - 紧急)

#### Task 1.1: 房源操作权限校验

**问题：** `HouseCommandServiceImpl` 的 `deleteHouse()` 和 `toggleStatus()` 方法缺少归属校验

**风险等级：** 🔴 高危 - 任意房东可删除他人房源

**涉及文件：**
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/service/impl/HouseCommandServiceImpl.java`

**修复方案：**
```java
// deleteHouse() 方法添加权限校验
public void deleteHouse(Long id) {
    House house = houseService.getById(id);
    if (house == null || house.getIsDeleted() == 1) {
        throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
    }
    // 新增：权限校验
    if (!UserContext.getRequiredUserId().equals(house.getLandlordId())) {
        throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
    }
    // ... 原有逻辑
}

// toggleStatus() 方法添加权限校验
public void toggleStatus(Long id) {
    House house = houseService.getById(id);
    // 新增：权限校验
    if (!UserContext.getRequiredUserId().equals(house.getLandlordId())) {
        throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
    }
    // ... 原有逻辑
}
```

**验收标准：**
- [ ] 房东只能删除/切换自己发布的房源
- [ ] 非归属房东操作返回 `HOUSE_NO_PERMISSION` 错误
- [ ] 单元测试覆盖权限校验逻辑

---

#### Task 1.2: 押金退款状态判断修复

**问题：** `RentBillServiceImpl.refundDeposit()` 中状态判断顺序错误

**风险等级：** 🐛 Bug - 可能导致退款逻辑异常

**涉及文件：**
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/service/impl/RentBillServiceImpl.java`

**修复方案：**
```java
// 修复前 (错误)
if (bill.getStatus() == BillStatusEnum.PAID) {
    throw new BusinessException(ResultCode.BILL_STATUS_ERROR, "押金尚未支付，无法退款");
}
if (bill.getStatus() == BillStatusEnum.REFUNDED) {
    throw new BusinessException(ResultCode.BILL_ALREADY_REFUNDED, "押金已退还");
}

// 修复后 (正确)
if (bill.getStatus() == BillStatusEnum.REFUNDED) {
    throw new BusinessException(ResultCode.BILL_ALREADY_REFUNDED, "押金已退还");
}
if (bill.getStatus() != BillStatusEnum.PAID) {
    throw new BusinessException(ResultCode.BILL_STATUS_ERROR, "押金尚未支付，无法退款");
}
```

**验收标准：**
- [ ] 已退款账单正确返回 `BILL_ALREADY_REFUNDED`
- [ ] 非已支付状态正确返回 `BILL_STATUS_ERROR`
- [ ] 添加退款状态判断单元测试

---

### Phase 2: 架构解耦 (P1 - 重要)

#### Task 2.1: 消除合同-账单循环依赖

**问题：** `AgreementServiceImpl` 与 `RentBillServiceImpl` 通过 `@Lazy` 双向依赖

**风险等级：** ⚠️ 高 - 设计缺陷，可能导致初始化问题和难以测试

**重构方案：**

```
方案 A: 领域事件解耦 (推荐)
┌─────────────────┐         ┌─────────────────┐
│ AgreementService │ ──事件──▶│ BillEventListener │
└─────────────────┘         └────────┬────────┘
                                     │
                            ┌────────▼────────┐
                            │  RentBillService │
                            └─────────────────┘

方案 B: 协调器模式
┌─────────────────────┐
│ AgreementCoordinator │
│  ├── AgreementService │
│  └── RentBillService  │
└─────────────────────┘
```

**涉及文件：**
- 新建: `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/event/AgreementSignedEvent.java`
- 新建: `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/listener/AgreementEventListener.java`
- 修改: `AgreementServiceImpl.java` - 移除 `RentBillService` 依赖
- 修改: `RentBillServiceImpl.java` - 移除 `AgreementService` 依赖

**实现步骤：**
1. 创建 `AgreementSignedEvent` 事件类
2. 在 `AgreementServiceImpl.doLandlordSignInTransaction()` 中发布事件
3. 创建 `AgreementEventListener` 监听事件并调用 `RentBillService.createDepositBill()` 和 `createRentBill()`
4. 移除双向 `@Lazy` 依赖

**验收标准：**
- [ ] 移除所有 `@Lazy` 注解
- [ ] 合同签署后正确生成押金和租金账单
- [ ] 事务一致性保证（使用 `@TransactionalEventListener`）

---

#### Task 2.2: 服务层单一职责拆分

**问题：** 多个服务类职责过多，违反 SRP

**涉及服务：**

| 服务类 | 行数 | 拆分方案 |
|--------|------|---------|
| `HouseServiceImpl` | 1367 | 已拆分为 Query/Command，需继续清理 |
| `AgreementServiceImpl` | 671 | 拆分为状态管理、通知、锁服务 |
| `RentBillServiceImpl` | 600 | 拆分为创建、支付、查询服务 |
| `AppointmentServiceImpl` | 980 | 需评估拆分 |

**Task 2.2.1: AgreementService 拆分**

```
AgreementServiceImpl (671行)
    │
    ├── AgreementStateService (状态转换)
    │   ├── createAgreement()
    │   ├── tenantSign()
    │   ├── landlordSign()
    │   ├── approveAgreement()
    │   ├── rejectAgreement()
    │   ├── cancelAgreement()
    │   └── terminateAgreement()
    │
    ├── AgreementNotificationService (通知)
    │   └── sendAgreementMessage()
    │
    ├── AgreementLockService (分布式锁)
    │   └── executeWithLock()
    │
    └── AgreementServiceImpl (协调器)
        └── 组合上述服务
```

**新建文件：**
- `agreement/service/AgreementStateService.java`
- `agreement/service/impl/AgreementStateServiceImpl.java`
- `agreement/service/AgreementNotificationService.java`
- `agreement/service/impl/AgreementNotificationServiceImpl.java`

**验收标准：**
- [ ] `AgreementServiceImpl` 行数控制在 300 行以内
- [ ] 每个拆分服务职责单一
- [ ] 现有功能不受影响

---

#### Task 2.3: 通知逻辑统一提取

**问题：** 消息发送逻辑分散在各服务私有方法中

**涉及文件：**
- `AgreementServiceImpl.sendAgreementMessage()`
- `HouseCommandServiceImpl.sendHouseMessage()`
- `RentBillServiceImpl.sendDepositRefundMessage()`
- `AppointmentServiceImpl` 中的消息发送

**重构方案：**
```java
// 新建统一的消息构建服务
@Service
public class DomainMessageService {

    public void sendAgreementMessage(Long receiverId, String bizType,
            Long agreementId, String title, String content,
            Consumer<Long> callback) {
        // 统一的消息发送逻辑
    }

    public void sendHouseMessage(Long receiverId, String bizType,
            Long houseId, String title, String content,
            Consumer<Long> callback) {
        // 统一的消息发送逻辑
    }
}
```

**验收标准：**
- [ ] 所有业务服务移除私有消息发送方法
- [ ] 统一使用 `DomainMessageService`
- [ ] 消息格式一致性验证

---

### Phase 3: 并发控制统一 (P2 - 一般)

#### Task 3.1: 分布式锁模板封装

**问题：** 分布式锁使用模式重复且不一致

**重构方案：**
```java
// 新建分布式锁模板
@Service
@RequiredArgsConstructor
public class DistributedLockTemplate {

    private final RedissonClient redissonClient;

    public <T> T executeWithLock(String lockKey, Duration waitTime, Duration leaseTime,
                                  Supplier<T> action) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            if (lock.tryLock(waitTime.toMillis(), leaseTime.toMillis(), TimeUnit.MILLISECONDS)) {
                return action.get();
            }
            throw new BusinessException(ResultCode.SYSTEM_BUSY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public void executeWithLock(String lockKey, Duration waitTime, Duration leaseTime,
                                 Runnable action) {
        executeWithLock(lockKey, waitTime, leaseTime, () -> { action.run(); return null; });
    }
}
```

**涉及文件修改：**
- `AgreementServiceImpl` - 使用 `DistributedLockTemplate`
- `RentBillServiceImpl` - 使用 `DistributedLockTemplate`

**验收标准：**
- [ ] 移除所有手写锁模板代码
- [ ] 锁等待时间和持有时间可配置化
- [ ] 单元测试覆盖

---

#### Task 3.2: 房源操作并发保护

**问题：** `HouseCommandServiceImpl` 的状态操作缺少并发控制

**涉及方法：**
- `auditHouse()`
- `offlineHouse()`
- `toggleStatus()`

**修复方案：**
```java
public void toggleStatus(Long id) {
    String lockKey = "lock:house:status:" + id;
    lockTemplate.executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(10), () -> {
        House house = houseService.getById(id);
        // ... 原有逻辑
    });
}
```

---

### Phase 4: 测试覆盖提升 (P3 - 改进)

#### Task 4.1: 核心业务单元测试

**测试范围：**

| 模块 | 测试类 | 覆盖场景 |
|------|--------|---------|
| Agreement | `AgreementServiceImplTest` | 状态转换、并发签约、超时作废 |
| Bill | `RentBillServiceImplTest` | 支付、退款、逾期标记 |
| House | `HouseCommandServiceImplTest` | 权限校验、状态切换 |

**覆盖率目标：** 核心业务方法 > 80%

---

#### Task 4.2: 集成测试补充

**测试场景：**
- 合同签署完整流程
- 账单支付与退款流程
- 房源发布-审核-下架流程

---

## 三、重构路线图

```
Week 1: Phase 1 (安全修复)
├── Day 1-2: Task 1.1 房源权限校验
└── Day 3:   Task 1.2 押金退款修复 + 发布

Week 2-3: Phase 2 (架构解耦)
├── Day 1-3: Task 2.1 消除循环依赖
├── Day 4-5: Task 2.2 服务拆分
└── Day 5:   Task 2.3 通知统一

Week 4: Phase 3 (并发控制)
├── Day 1-2: Task 3.1 锁模板封装
└── Day 3:   Task 3.2 房源并发保护

Week 5+: Phase 4 (测试覆盖)
├── 单元测试补充
└── 集成测试补充
```

---

## 四、风险评估与回滚策略

### 风险点

| 风险 | 影响 | 缓解措施 |
|------|------|---------|
| 事件驱动重构 | 事务一致性 | 使用 `@TransactionalEventListener(phase = AFTER_COMMIT)` |
| 服务拆分 | 接口变更 | 保留 Facade 接口，内部委托实现 |
| 锁模板替换 | 死锁风险 | 灰度发布，监控锁等待时间 |

### 回滚策略

1. 每个任务独立分支，合并前 Code Review
2. 保留原服务接口，新服务作为内部实现
3. 数据库无变更，支持快速回滚代码

---

## 五、验收清单

### Phase 1
- [ ] 房源删除/状态切换权限校验通过
- [ ] 押金退款状态判断正确
- [ ] 相关单元测试通过

### Phase 2
- [ ] 无 `@Lazy` 循环依赖
- [ ] 服务类行数 < 300
- [ ] 消息发送统一入口

### Phase 3
- [ ] 分布式锁使用统一模板
- [ ] 无手写锁代码

### Phase 4
- [ ] 核心业务单元测试覆盖率 > 80%
- [ ] 集成测试通过

---

## 六、参考资料

- [SOLID 原则详解](https://en.wikipedia.org/wiki/SOLID)
- [Spring 事件驱动架构](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html#context-functionality-events)
- [Redisson 分布式锁最佳实践](https://github.com/redisson/redisson/wiki/8.-Distributed-locks-and-synchronizers)

---

*文档版本: 1.0*
*创建日期: 2026-03-27*
*负责人: Backend Team*
