# Docker 部署指南

## 部署模式

项目现在提供两套 Docker 编排：

- [docker-compose.yml](/mnt/e/workspaceidea/renthouse-admin-h5-backend/docker-compose.yml)
  - 面向本地调试
  - 直接暴露 `backend/admin/h5/minio/rabbitmq/xxl-job`
- [docker-compose.prod.yml](/mnt/e/workspaceidea/renthouse-admin-h5-backend/docker-compose.prod.yml)
  - 面向生产部署
  - 由 `gateway` 统一收口 `80/443`
  - 其余服务仅走容器内网络，或只绑定到 `127.0.0.1`

## 生产架构

```mermaid
graph TB
    Internet[公网用户]

    subgraph Gateway
        Gateway[gateway<br/>Nginx<br/>:80/:443]
    end

    subgraph App
        H5[h5<br/>Vue3 + Nginx]
        Admin[admin<br/>Vue3 + Nginx]
        Backend[backend<br/>Spring Boot]
    end

    subgraph Infra
        MySQL[mysql]
        Redis[redis]
        RabbitMQ[rabbitmq]
        MinIO[minio]
        MinIOInit[minio-init]
        XXL[xxl-job-admin]
    end

    Internet --> Gateway
    Gateway --> H5
    Gateway --> Admin
    Gateway --> Backend
    Gateway --> MinIO

    Backend --> MySQL
    Backend --> Redis
    Backend --> RabbitMQ
    Backend --> MinIO
    Backend --> XXL
    MinIOInit --> MinIO
    XXL --> MySQL
```

## 端口暴露策略

### 本地调试

| 服务 | 暴露端口 |
|------|----------|
| backend | `18080:8080` |
| admin | `8081:80` |
| h5 | `8082:80` |
| mysql | `3306:3306` |
| redis | `6379:6379` |
| minio | `9000:9000`、`9001:9001` |
| rabbitmq | `5672:5672`、`15672:15672` |
| xxl-job-admin | `9100:8080` |

### 生产部署

| 服务 | 暴露策略 |
|------|----------|
| gateway | 公网暴露 `80:80`、`443:443` |
| minio console | `127.0.0.1:9001:9001` |
| rabbitmq console | `127.0.0.1:15672:15672` |
| xxl-job-admin | `127.0.0.1:9100:8080` |
| backend/admin/h5/mysql/redis/minio api | 不直接暴露 |

## 数据库初始化

MySQL 首次启动且数据卷为空时，自动按顺序执行：

1. [rent_house_db-new.sql](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/sql/rent_house_db-new.sql)
2. [rent_house_seed.sql](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/sql/rent_house_seed.sql)
3. [xxl_job.sql](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/sql/xxl_job.sql)

默认管理员账号：

- 用户名：`admin`
- 密码：`Admin@123456`

注意：

- 初始化 SQL 只在 MySQL 数据卷为空时执行一次。
- 如果需要重做首装，请先删除 MySQL 数据卷。

## 本地调试启动

```bash
cp .env.example .env
docker compose up -d --build
docker compose logs -f backend
```

本地访问地址：

- 后端 API：`http://localhost:18080`
- 管理端：`http://localhost:8081`
- H5：`http://localhost:8082`
- MinIO Console：`http://localhost:9001`
- RabbitMQ 管理台：`http://localhost:15672`
- XXL-JOB Admin：`http://localhost:9100/xxl-job-admin`

## 生产部署步骤

### 1. 准备域名

至少准备以下域名并解析到服务器：

- `你的主域名`
- `admin.你的域名`
- `static.你的域名`

### 2. 准备环境变量

```bash
cp .env.example .env
```

至少修改这些值：

- `MYSQL_ROOT_PASSWORD`
- `MINIO_ROOT_PASSWORD`
- `RABBITMQ_PASSWORD`
- `FILE_DOMAIN_MINIO=https://static.你的域名/`
- `BACKEND_IMAGE`
- `ADMIN_IMAGE`
- `H5_IMAGE`

说明：

- `BACKEND_IMAGE` / `ADMIN_IMAGE` / `H5_IMAGE` 建议改成你 CI 推送出的固定 tag
- `FILE_DOMAIN_MINIO` 需要和生产网关里的 `static` 域名保持一致

### 3. 准备证书

创建证书目录：

```bash
mkdir -p deploy/nginx/ssl deploy/nginx/acme
```

将证书放到：

- `deploy/nginx/ssl/fullchain.pem`
- `deploy/nginx/ssl/privkey.pem`

### 4. 修改生产网关配置

编辑 [default.prod.conf](/mnt/e/workspaceidea/renthouse-admin-h5-backend/deploy/nginx/default.prod.conf)：

- 把 `server_name` 改成你的真实域名
- 如 bucket 名称不是 `rent-house`，修改 `proxy_pass http://minio_upstream/rent-house/;`

### 5. 启动生产编排

```bash
docker compose -f docker-compose.prod.yml up -d
```

### 6. 验证访问

- `https://你的主域名`
- `https://admin.你的域名`
- `https://static.你的域名/upload/...`

## 生产运维入口

以下管理入口仅绑定到宿主机回环地址，建议通过 SSH 隧道访问：

```bash
ssh -L 9001:127.0.0.1:9001 -L 15672:127.0.0.1:15672 -L 9100:127.0.0.1:9100 user@your-server
```

转发后本地访问：

- MinIO Console：`http://127.0.0.1:9001`
- RabbitMQ 管理台：`http://127.0.0.1:15672`
- XXL-JOB Admin：`http://127.0.0.1:9100/xxl-job-admin`

## 常用运维命令

本地调试：

```bash
docker compose ps
docker compose logs -f backend
docker compose restart backend
docker compose down
docker compose down -v
```

生产部署：

```bash
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs -f gateway
docker compose -f docker-compose.prod.yml logs -f backend
docker compose -f docker-compose.prod.yml restart gateway
docker compose -f docker-compose.prod.yml down
docker compose -f docker-compose.prod.yml down -v
```

## 说明

- 生产模式下，前端仍通过 `/api` 访问后端，但入口由 `gateway` 统一代理
- `/ws/notify` 和 `/api/ai/stream/v2` 也由 `gateway` 统一处理
- 若生产环境要接 CDN，可继续让 CDN 指向 `static` 子域
