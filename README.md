# RentHouse Monorepo Docker 化说明

本仓库包含：
- `backend/` Spring Boot API
- `admin/` Vue3 管理端
- `h5/` Vue3 H5 端
- `docs/` 项目文档
  - `docs/agreement-timeout-recovery.md` 合同超时清理与恢复机制（含 MQ/XXL-JOB 时序图）

## 本地启动
1. 准备环境变量
   - 复制 `.env.example` 为 `.env` 并按需修改。
2. 启动全部服务
   ```bash
   docker compose up -d --build
   ```

## 服务访问
- 后端 API: http://localhost:8080
- 管理端: http://localhost:8081
- H5 端: http://localhost:8082
- MinIO API: http://localhost:9000
- MinIO Console: http://localhost:9001
- RabbitMQ 管理台: http://localhost:15672 (默认账号: guest / guest)
- XXL-JOB Admin: http://localhost:9100/xxl-job-admin (默认账号: admin / 123456)

## H5 常用页面
- 我的账单：`/bill/list`
- 收款明细（房东）：`/bill/receipt`

## 前端 /api 统一入口
前端构建时注入 `VITE_APP_BASE_API=/api`，Nginx 反向代理 `/api` 到 `backend:8080`，避免跨域。

## 关键环境变量说明
`.env` 中常用参数（示例见 `.env.example`）：
- `MYSQL_ROOT_PASSWORD` / `MYSQL_DATABASE`
- `REDIS_PASSWORD`（可空）
- `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD` / `MINIO_BUCKET`
- `MINIO_DOMAIN`（若前端需直连对象存储，请配置为外部可访问域名，建议以 `/` 结尾）
- `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` / `RABBITMQ_VHOST`
- `XXL_JOB_ADMIN_ADDRESSES` / `XXL_JOB_ACCESS_TOKEN`

## 常见问题排查
- MySQL 连接失败
  - 确认 `MYSQL_ROOT_PASSWORD`、`MYSQL_DATABASE` 与后端环境变量一致。
  - 查看 `mysql` 容器日志：`docker logs renthouse-mysql`。
- 跨域或接口 404
  - 确认前端请求走 `/api`，并由 Nginx 反代到 `backend:8080`。
  - 查看 `admin`/`h5` 容器日志与 Nginx 配置。
- RabbitMQ 消息转换失败（如 `MessageConversionException`）
  - 后端消费端已统一使用 JSON 转换器；若仍报错，确认生产/消费消息类型一致。
- 聊天会话列表分页异常或缺失
  - `/chat/session/list` 需传 `roleType`（`tenant`/`landlord`）以及复合游标 `cursorLastMsgId` + `cursorSessionId`。
- MyBatis-Plus 乐观锁更新失败
  - 已开启 `@Version` 乐观锁拦截器；并发写入时可能返回 0 行更新，请在业务层处理并发冲突。
- 前端 ID 精度异常（如合同 ID 末位变化）
  - 后端已统一将 `Long` 以字符串返回；前端禁止对业务 ID 使用 `Number(...)` 强转。
  - 路由参数、请求参数中的 `agreementId/houseId/userId` 等应按字符串传递。
- MinIO bucket 不存在
  - `minio-init` 会自动创建 `MINIO_BUCKET`，如失败可查看日志：`docker logs renthouse-minio-init`。
  - 进入 MinIO Console 手动创建并确认 bucket 名称一致。

## 浏览量统计说明
- 定时同步浏览量后会清理 `house:sync_set` 成员，避免集合膨胀与重复遍历。
