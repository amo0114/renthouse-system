# 合同超时清理与恢复机制

本文档描述“超时合同自动作废”的调用链、时序与关键配置，覆盖 MQ 延迟消息与 XXL-JOB 兜底扫描两条路径。

## 背景与目标
- 避免合同停留在待签状态过久，释放房源占用。
- 对流程中合同执行超时作废，保证数据一致性与幂等性。

## 调用链概览
1) 合同创建/流程推进时刷新 `sign_deadline` 并发送延迟消息  
2) RabbitMQ 延迟消息到期触发消费者，校验状态与 deadline 后作废  
3) XXL-JOB 定时兜底扫描，批量作废超时合同（防 MQ 丢失或异常）

## 时序图一：MQ 延迟消息超时作废
```mermaid
sequenceDiagram
    participant User as 用户
    participant API as AgreementService
    participant MQ as RabbitMQ
    participant Consumer as AgreementTimeoutConsumer
    participant DB as DB

    User->>API: 创建/审批/签署合同
    API->>DB: 保存合同 & 更新 sign_deadline
    API->>MQ: 发送延迟消息(x-delay)
    MQ-->>Consumer: 到期投递 timeout 消息
    Consumer->>DB: 查询合同状态/截止时间
    alt deadline 未过期或已变更
        Consumer-->>DB: 忽略
    else 超时且流程中
        Consumer->>DB: 作废合同(状态 -> INVALID)
    end
```

## 时序图二：XXL-JOB 兜底扫描
```mermaid
sequenceDiagram
    participant Job as XXL-JOB
    participant API as AgreementService
    participant DB as DB

    Job->>API: agreementExpireScanTask
    API->>DB: 查询超时合同ID(分批)
    loop 批量处理
        API->>DB: 幂等作废超时合同
    end
```

## 关键配置项

### RabbitMQ
- 交换机：`rent.agreement.delay.exchange`（类型：`x-delayed-message`）
- 队列：`rent.agreement.timeout.queue`
- 路由键：`agreement.timeout`
- 消息头：`x-delay`（单位：毫秒）

### XXL-JOB
- 任务名：`agreementExpireScanTask`
- 建议 cron：`0 */10 * * * ?`
- 批处理：每次最多处理 5000 条（单批 200）

### 超时策略
- WAIT_SIGN：24h（房东审批前）
- WAIT_TENANT_SIGN：2h（租客签署）
- WAIT_LANDLORD_SIGN：24h（房东签署）

## 注意事项
- 超时作废需幂等：仅当合同状态仍处于流程中且 `sign_deadline <= now` 时才作废。
- `sign_deadline` 更新后，旧的延迟消息必须被忽略（通过 `deadlineEpochMs` 对比）。
- MQ 消息异常时，XXL-JOB 兜底扫描确保最终一致。

## 通知说明
- 超时作废成功后，系统会给租客与房东各发送一条站内通知（SysMessage）并通过 WebSocket 推送。
- 通知通过 `notify.exchange` 统一派发，消费端负责落库与 WS 推送。
