# 租房系统 - 报修模块设计文档 (Repair Module Design)

本文档详细描述了报修模块的业务逻辑、状态流转以及前后端交互流程。该模块旨在实现租客发起报修、房东处理、费用结算与评价的完整闭环。

## 1. 核心业务实体

### 1.1 报修工单 (RepairOrder)
对应数据库表 `repair_order`。

| 字段 | 类型 | 说明 | 备注 |
| :--- | :--- | :--- | :--- |
| `order_no` | String | 工单编号 | 唯一标识，格式如 `RP202502090001` |
| `house_id` | Long | 房源ID | 关联房源 |
| `agreement_id` | Long | 合同ID | **关键**：锁定报修发生的租赁周期 |
| `user_id` | Long | 报修人ID | 租客 |
| `landlord_id` | Long | 房东ID | 责任人 |
| `status` | Enum | 状态 | 0-待处理, 1-处理中, 2-已完成, 3-已取消, 4-已拒绝 |
| `cost` | Decimal | 维修费用 | 实际产生的费用 |
| `cost_bearer` | Byte | 费用承担 | 1-房东, 2-租客, 3-共同 |

### 1.2 报修类型来源（字典驱动）
- 报修类型统一来自系统字典 `repair_type`，不再使用前后端硬编码。
- `repair_order.type` 存储字典项 `value`（建议数字字符串，如 `1/2/3`，后端按 `Byte` 使用）。
- 提交报修时，后端会校验 `type` 是否在启用字典项中，不合法直接拒绝。
- 查询列表时，后端返回 `typeName`（字典 label）供前端直接展示。

### 1.3 状态机流转 (State Machine)

```mermaid
stateDiagram-v2
    [*] --> WAIT_HANDLE: 租客提交
    WAIT_HANDLE --> HANDLING: 房东受理
    WAIT_HANDLE --> REJECTED: 房东拒绝
    WAIT_HANDLE --> CANCELLED: 租客取消
    HANDLING --> COMPLETED: 房东确认完成(录入费用)
    COMPLETED --> [*]: 租客评价/系统归档
```

---

## 2. 详细业务流程与时序图

### 2.1 场景一：租客发起报修
租客在前端填写报修信息，系统自动关联当前生效的合同与房源。

```mermaid
sequenceDiagram
    participant Tenant as 租客(H5)
    participant API as RepairController
    participant Service as RepairService
    participant Agreement as AgreementService
    participant DB as 数据库

    Tenant->>API: POST /repair/submit (type, content, images, time)
    API->>Service: submit(dto)
    Service->>Agreement: 查询当前用户"已生效"的合同
    Agreement-->>Service: 返回 Agreement (houseId, landlordId)
    
    alt 无有效合同
        Service-->>API: 抛出异常 "您当前没有在租房源"
    else 有效合同
        Service->>DB: 生成 orderNo
        Service->>DB: INSERT repair_order (status=0)
        Service-->>API: 返回成功
    end
    API-->>Tenant: 提交成功，等待房东处理
```

### 2.2 场景二：房东处理与维修
房东收到通知后受理，并在线下安排维修。

```mermaid
sequenceDiagram
    participant Landlord as 房东
    participant API as RepairController
    participant Service as RepairService
    participant DB as 数据库

    Landlord->>API: POST /repair/handle/{id} (status=1)
    API->>Service: handleOrder(id)
    Service->>DB: UPDATE status=1, handle_time=NOW()
    DB-->>Service: OK
    Service-->>API: 受理成功
```

### 2.3 场景三：维修完成与费用结算 (闭环核心)
维修结束后，房东录入结果和费用。**如果费用由租客承担，系统自动生成账单。**

```mermaid
sequenceDiagram
    participant Landlord as 房东
    participant API as RepairController
    participant Service as RepairService
    participant BillService as RentBillService
    participant DB as 数据库

    Landlord->>API: POST /repair/complete/{id} (cost=100, bearer=2租客, remark)
    API->>Service: completeOrder(id, dto)
    
    Service->>DB: UPDATE status=2, complete_time=NOW(), cost=100...
    
    alt 费用承担方 == 租客 (bearer=2)
        Service->>BillService: createRepairBill(repairOrder)
        BillService->>DB: INSERT rent_bill (type=4其他, amount=100)
        Note right of BillService: 生成一笔待支付账单
    end
    
    Service-->>API: 完成并在后台生成账单
```

### 2.4 场景四：租客评价
租客确认维修结果并评分。

```mermaid
sequenceDiagram
    participant Tenant as 租客
    participant API as RepairController
    participant Service as RepairService
    participant DB as 数据库

    Tenant->>API: POST /repair/score/{id} (score=5)
    API->>Service: rateOrder(id, score)
    Service->>DB: UPDATE repair_order SET score=5 WHERE id=...
    Service-->>API: 评价成功
```

---

## 3. 接口设计 (API Definitions)

### 3.1 租客端
*   `GET /repair/repairOrder/myPage`: 分页查询我的报修
*   `GET /repair/repairOrder/detail/{id}`: 查看详情
*   `POST /repair/repairOrder/submit`: 提交报修
*   `PUT /repair/repairOrder/cancel/{id}`: 取消报修
*   `PUT /repair/repairOrder/score/{id}`: 评价

### 3.2 房东端/管理端
*   `GET /repair/repairOrder/landlordPage`: 房东报修列表
*   `PUT /repair/repairOrder/handle/{id}`: 受理 (待处理 -> 处理中)
*   `PUT /repair/repairOrder/reject/{id}`: 拒绝 (待处理 -> 已拒绝)
*   `PUT /repair/repairOrder/complete/{id}`: 完成 (处理中 -> 已完成)
*   `GET /admin/repair/page`: 管理员审计查看全部报修（只读，无处理权限）

## 4. 数据库索引策略
*   `uk_order_no`: 唯一索引，防止重复提交
*   `idx_user`: 加速租客列表查询
*   `idx_landlord`: 加速房东列表查询
*   `idx_status`: 方便按状态筛选

## 5. 节点通知与异步策略

### 5.1 通知节点
* `submit`: 通知房东有新的报修工单
* `handle`: 通知租客报修已受理
* `complete`: 通知租客报修已完成（可评价）
* `cancel`: 通知房东报修已取消
* `score`: 通知房东收到租客评价

### 5.2 实现方式（复用预约模块）
* 业务流程中先同步写入 `sys_message`（`type=REPAIR`）
* 使用 `TransactionSynchronization.afterCommit` 在事务提交后发 MQ（`notify.exchange` + `notify.repair`）
* 消费端按 `messageId` 回查 `sys_message`，并通过 WS 推送给目标用户

### 5.3 图片绑定时机
* 报修提交成功后（事务提交后）异步绑定故障图片
* 绑定目标：`file_detail.object_id = repairOrderId`，`object_type = REPAIR_ORDER`
* 失败仅记录日志，不影响报修主流程
* 当工单被租客取消或房东拒绝时，关联图片会被标记为 `TO_DELETE`，由 XXL-JOB 定时清理
