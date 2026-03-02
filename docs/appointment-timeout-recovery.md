# 预约过期清理与恢复机制

本文档描述"过期预约自动处理"的调用链、时序与关键配置，覆盖 MQ 延迟消息与 XXL-JOB 兜底扫描两条路径。

## 背景与目标

- 避免预约长期停留在无效状态，保持数据一致性
- 自动处理未确认预约和已确认但未到场的爽约情况
- 及时通知用户预约状态变更

## 业务规则

| 场景 | 初始状态 | 触发条件 | 目标状态 | 通知 |
|------|----------|----------|----------|------|
| 预约未确认 | 待确认(0) | 预约开始时间已过 | 已取消(2) | 租客、房东 |
| 预约已确认未到场 | 已确认(1) | 预约结束时间已过 | 已爽约(4) | 租客、房东 |

## 调用链概览

1. 创建预约时发送延迟消息（检查是否已确认）
2. 确认预约时发送延迟消息（检查是否已到场）
3. RabbitMQ 延迟消息到期触发消费者，校验状态与时间后执行
4. XXL-JOB 定时兜底扫描，批量处理过期预约（防 MQ 丢失或异常）

## 时序图一：MQ 延迟消息处理

```mermaid
sequenceDiagram
    participant User as 用户
    participant API as AppointmentService
    participant MQ as RabbitMQ
    participant Consumer as AppointmentTimeoutConsumer
    participant DB as DB

    User->>API: 创建预约
    API->>DB: 保存预约 (status=待确认)
    API->>MQ: 发送延迟消息(x-delay=appoint_start - now)
    MQ-->>Consumer: 到期投递 CANCEL 消息
    Consumer->>DB: 查询预约状态
    alt 已确认或已取消
        Consumer-->>DB: 忽略
    else 仍待确认且时间已过
        Consumer->>DB: 更新为已取消
        Consumer->>DB: 发送通知给租客和房东
    end

    Note over API,MQ: 房东确认预约后
    User->>API: 确认预约
    API->>DB: 更新 status=已确认
    API->>MQ: 发送延迟消息(x-delay=appoint_end - now)
    MQ-->>Consumer: 到期投递 NO_SHOW 消息
    Consumer->>DB: 查询预约状态
    alt 已完成或已取消
        Consumer-->>DB: 忽略
    else 仍已确认且时间已过
        Consumer->>DB: 更新为已爽约
        Consumer->>DB: 发送通知给租客和房东
    end
```

## 时序图二：XXL-JOB 兜底扫描

```mermaid
sequenceDiagram
    participant Job as XXL-JOB
    participant API as AppointmentService
    participant DB as DB

    Job->>API: appointmentExpireScanTask
    API->>DB: 查询待确认且 appoint_start < now
    loop 批量处理
        API->>DB: 更新为已取消 + 发送通知
    end
    API->>DB: 查询已确认且 appoint_end < now
    loop 批量处理
        API->>DB: 更新为已爽约 + 发送通知
    end
```

## 关键配置项

### RabbitMQ

| 配置项 | 值 | 说明 |
|--------|-----|------|
| 交换机 | `rent.appointment.delay.exchange` | 类型：`x-delayed-message` |
| 队列 | `rent.appointment.timeout.queue` | 持久化队列 |
| 路由键 | `appointment.timeout` | - |
| 消息头 | `x-delay` | 延迟时间（毫秒） |

### XXL-JOB

| 配置项 | 值 |
|--------|-----|
| 任务名 | `appointmentExpireScanTask` |
| 建议 cron | `0 */10 * * * ?`（每10分钟） |
| 批处理 | 每批 200 条，单次最多 5000 条 |

### 消息体结构

```java
public class AppointmentTimeoutMsg {
    private Long appointmentId;      // 预约ID
    private String expireType;       // CANCEL / NO_SHOW
    private Long deadlineEpochMs;    // 截止时间戳（防旧消息误杀）
}
```

## 注意事项

1. **幂等性保证**：状态更新使用条件更新，仅当状态符合预期时才执行
2. **防旧消息误杀**：通过 `deadlineEpochMs` 对比，忽略已刷新的预约
3. **MQ 消息丢失兜底**：XXL-JOB 定时扫描确保最终一致性
4. **通知机制**：状态变更后通过站内信通知双方用户

## 相关代码

| 模块 | 文件 | 说明 |
|------|------|------|
| DTO | `AppointmentTimeoutMsg.java` | 超时消息载体 |
| MQ常量 | `MqConstants.java` | 队列、交换机定义 |
| 生产者 | `AppointmentTimeoutProducer.java` | 发送延迟消息 |
| 消费者 | `AppointmentTimeoutConsumer.java` | 消费超时消息 |
| 服务层 | `AppointmentServiceImpl.java` | 过期处理方法 |
| 定时任务 | `AppointmentExpireScanTask.java` | XXL-JOB 兜底扫描 |
