# XXL-JOB 定时任务配置

## 概述

系统使用 XXL-JOB 2.4.0 管理分布式定时任务。调度中心以 Docker 容器方式部署，执行器集成在 Backend 应用中。

## 访问信息

| 项目 | 值 |
|------|-----|
| 管理台地址 | http://localhost:9100/xxl-job-admin |
| 默认账号 | admin / 123456 |
| 执行器名称 | `rent-house-backend` |
| 执行器端口 | 9999 |

## 配置参数

```yaml
xxl:
  job:
    admin:
      addresses: ${XXL_JOB_ADMIN_ADDRESSES:http://localhost:9100/xxl-job-admin}
    accessToken: ${XXL_JOB_ACCESS_TOKEN:default_token}
    executor:
      appname: ${XXL_JOB_EXECUTOR_APPNAME:rent-house-backend}
      port: ${XXL_JOB_EXECUTOR_PORT:9999}
      logpath: ${XXL_JOB_EXECUTOR_LOGPATH:/data/applogs/xxl-job/jobhandler}
      logretentiondays: ${XXL_JOB_EXECUTOR_LOGRETENTIONDAYS:30}
```

## 任务注册指南

### 1. 创建执行器

首次使用需要在 XXL-JOB 管理台注册执行器：

1. 登录管理台
2. 进入「执行器管理」
3. 新增执行器：
   - AppName: `rent-house-backend`
   - 名称: 租房系统
   - 注册方式: 自动注册

### 2. 注册任务

进入「任务管理」，为以下每个任务创建配置：

| 任务 Handler | Cron 表达式 | 说明 |
|--------------|-------------|------|
| `agreementExpireJob` | `0 0 0 * * ?` | 每日 0 点 — 合同到期自动处理 |
| `agreementExpireScanTask` | `0 */10 * * * ?` | 每 10 分钟 — 合同签署超时兜底扫描 |
| `appointmentExpireScanTask` | `0 */5 * * * ?` | 每 5 分钟 — 预约超时兜底扫描 |
| `billOverdueScanTask` | `0 0 1 * * ?` | 每日 1 点 — 账单逾期标记 |
| `dataCleanupTask` | `0 0 4 * * ?` | 每日 4 点 — 历史数据物理删除 |
| `syncHouseViewCountHandler` | `0 */30 * * * ?` | 每 30 分钟 — 浏览量 Redis→MySQL 同步 |
| `fileOrphanCleanupJob` | `0 0 3 * * ?` | 每日 3 点 — 孤儿文件清理 |

### 3. 配置参数

每个任务的配置建议：

| 参数 | 推荐值 |
|------|--------|
| 路由策略 | 第一个 |
| 阻塞处理 | 丢弃后续调度 |
| 任务超时 | 300（秒） |
| 失败重试 | 1 次 |

## 任务详细说明

### 合同到期处理 (agreementExpireJob)

- **频率**：每日 0:00
- **逻辑**：查询 `end_date < 今天` 且状态为 `已生效` 的合同，批量更新为 `已到期`，同时将房源状态恢复为 `已发布`

### 合同超时兜底 (agreementExpireScanTask)

- **频率**：每 10 分钟
- **逻辑**：作为 MQ 延迟消息的兜底机制，扫描 `sign_deadline < 当前时间` 且状态为待签署系列的合同，批量作废

### 预约超时兜底 (appointmentExpireScanTask)

- **频率**：每 5 分钟
- **逻辑**：扫描过期未处理的预约，自动取消未确认预约，标记已确认但超时的预约为爽约

### 账单逾期扫描 (billOverdueScanTask)

- **频率**：每日 1:00
- **逻辑**：查询 `due_date < 今天` 且状态为 `待支付` 的账单，批量标记为 `已逾期`

### 数据清理 (dataCleanupTask)

- **频率**：每日 4:00
- **逻辑**：按数据类型和保留策略物理删除过期数据（详见 [[消息队列与定时任务]] 的数据清理策略表）

### 浏览量同步 (houseViewSyncTask)

- **频率**：每 30 分钟
- **逻辑**：将 Redis 中累积的浏览计数批量同步到 MySQL `house.view_count` 字段

### 孤儿文件清理 (fileOrphanCleanupTask)

- **频率**：每日 3:00
- **逻辑**：扫描 `file_detail` 表中状态为 `TEMP` 且创建时间超过阈值的文件记录，从 MinIO 删除文件并更新记录状态
