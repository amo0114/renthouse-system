# RentHouse Monorepo Docker 化说明

本仓库包含：
- `backend/` Spring Boot API
- `admin/` Vue3 管理端
- `h5/` Vue3 H5 端
- `deploy/` Docker、Nginx、SQL 部署资源
- `wiki/` 项目文档

## 本地调试启动

1. 准备环境变量
   ```bash
   cp .env.example .env
   ```
2. 启动本地调试编排
   ```bash
   docker compose up -d --build
   ```
3. 查看后端日志
   ```bash
   docker compose logs -f backend
   ```

本地调试暴露端口：
- 后端 API: `http://localhost:18080`
- 管理端: `http://localhost:8081`
- H5 端: `http://localhost:8082`
- MinIO API: `http://localhost:9000`
- MinIO Console: `http://localhost:9001`
- RabbitMQ 管理台: `http://localhost:15672`
- XXL-JOB Admin: `http://localhost:9100/xxl-job-admin`

## 生产部署启动

生产部署使用独立的 [docker-compose.prod.yml](/mnt/e/workspaceidea/renthouse-admin-h5-backend/docker-compose.prod.yml)，由 `gateway` 统一对外暴露 `80/443`，其余服务仅在容器网络内访问，或仅绑定到 `127.0.0.1` 供运维隧道使用。

### 启动前准备

1. 准备环境变量
   ```bash
   cp .env.example .env
   ```
2. 至少修改以下配置
   - `MYSQL_ROOT_PASSWORD`
   - `MINIO_ROOT_PASSWORD`
   - `RABBITMQ_PASSWORD`
   - `FILE_DOMAIN_MINIO=https://static.你的域名/`
   - `BACKEND_IMAGE`
   - `ADMIN_IMAGE`
   - `H5_IMAGE`
3. 准备证书目录
   ```bash
   mkdir -p deploy/nginx/ssl deploy/nginx/acme
   ```
4. 将证书放到
   - `deploy/nginx/ssl/fullchain.pem`
   - `deploy/nginx/ssl/privkey.pem`
5. 修改 [default.prod.conf](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/nginx/default.prod.conf) 中的 `server_name`

### 启动命令

```bash
docker compose -f docker-compose.prod.yml up -d
```

### 生产访问入口

- 主站 H5: `https://你的主域名`
- 管理端: `https://admin.你的域名`
- 文件域名: `https://static.你的域名`

### 生产端口暴露策略

- 公网暴露
  - `80/tcp` -> `gateway`
  - `443/tcp` -> `gateway`
- 仅本机回环绑定
  - `127.0.0.1:9001` -> MinIO Console
  - `127.0.0.1:15672` -> RabbitMQ 管理台
  - `127.0.0.1:9100` -> XXL-JOB Admin
- 不直接暴露
  - `backend`
  - `admin`
  - `h5`
  - `mysql`
  - `redis`
  - MinIO API `9000`

如需远程查看回环端口，建议使用 SSH 隧道：

```bash
ssh -L 9001:127.0.0.1:9001 -L 15672:127.0.0.1:15672 -L 9100:127.0.0.1:9100 user@your-server
```

## 数据库初始化

MySQL 数据卷为空时，会按顺序执行：

1. [rent_house_db-new.sql](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/sql/rent_house_db-new.sql)
2. [rent_house_seed.sql](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/sql/rent_house_seed.sql)
3. [xxl_job.sql](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/sql/xxl_job.sql)

默认管理员账号：
- 用户名：`admin`
- 密码：`Admin@123456`

注意：
- 初始化脚本仅在 MySQL 数据卷为空时执行。
- 若要重新初始化数据库，需要显式删除 MySQL 数据卷。

## 前端 API 入口

- 本地调试模式：各前端容器内部仍通过 `/api` 反代到 `backend:8080`
- 生产模式：由 `gateway` 统一反代 `/api`、`/ws/notify`、`/api/ai/stream/v2`

## 常见问题

- 后端 API 为什么不是 `8080`
  - 本地 Docker 暴露端口是 `18080:8080`，容器内还是 `8080`
- 为什么生产环境访问不到 `backend/admin/h5`
  - 生产模式只开放 `gateway`，其余服务不直接暴露公网端口
- MinIO 文件为什么打不开
  - 检查 `FILE_DOMAIN_MINIO` 是否和 `default.prod.conf` 中的 `static` 域名一致
  - 检查 `minio-init` 是否已成功创建 bucket
- 修改了 SQL 但没生效
  - MySQL 初始化脚本只在空数据卷首次启动时执行
