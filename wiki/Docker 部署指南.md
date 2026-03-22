# Docker 部署指南

## 服务架构

系统通过 Docker Compose 编排 9 个服务：

```mermaid
graph TB
    subgraph 应用层
        Backend[backend<br/>Spring Boot<br/>:18080→:8080]
        Admin[admin<br/>Vue3 + Nginx<br/>:8081→:80]
        H5[h5<br/>Vue3 + Nginx<br/>:8082→:80]
    end

    subgraph 数据层
        MySQL[mysql<br/>MySQL 8.4<br/>:3306]
        Redis[redis<br/>Redis 7.2 Alpine<br/>:6379]
    end

    subgraph 中间件
        RabbitMQ[rabbitmq<br/>3.12.10 + 延迟插件<br/>:5672 / :15672]
        MinIO[minio<br/>对象存储<br/>:9000 / :9001]
        MinIOInit[minio-init<br/>一次性桶创建]
        XXL[xxl-job-admin<br/>:9100→:8080]
    end

    Backend --> MySQL
    Backend --> Redis
    Backend --> RabbitMQ
    Backend --> MinIO
    Backend --> XXL
    Admin --> Backend
    H5 --> Backend
    MinIOInit --> MinIO
    XXL --> MySQL
```

## 快速启动

```bash
# 1. 准备环境变量
cp .env.example .env
# 编辑 .env 修改密码和密钥

# 2. 启动全部服务
docker compose up -d --build

# 3. 查看日志
docker compose logs -f backend
```

## 服务详情

### 基础设施服务

| 服务 | 镜像 | 端口映射 | 健康检查 | 数据卷 |
|------|------|----------|----------|--------|
| mysql | mysql:8.4 | 3306:3306 | mysqladmin ping | mysql-data |
| redis | redis:7.2-alpine | 6379:6379 | redis-cli ping | redis-data |
| minio | minio/minio:latest | 9000:9000, 9001:9001 | curl health/ready | minio-data |
| rabbitmq | heidiks/rabbitmq-delayed-message-exchange:3.12.10-management | 5672:5672, 15672:15672 | rabbitmq-diagnostics | rabbitmq-data |
| xxl-job-admin | xuxueli/xxl-job-admin:2.4.0 | 9100:8080 | 依赖 mysql healthy | - |

### 应用服务

| 服务 | 镜像 | 构建方式 | 端口映射 | 依赖 |
|------|------|----------|----------|------|
| backend | moyuan0115/renthouse-backend:dev | Maven 3.9.6 + JDK 17 多阶段构建 | 18080:8080 | mysql, redis, minio, rabbitmq |
| admin | moyuan0115/renthouse-admin:dev | Node 20 + Nginx 1.25 多阶段构建 | 8081:80 | backend |
| h5 | moyuan0115/renthouse-h5:dev | Node 20 + Nginx 1.25 多阶段构建 | 8082:80 | backend |

### 一次性服务

| 服务 | 镜像 | 用途 |
|------|------|------|
| minio-init | minio/mc:latest | 创建默认存储桶，设置公开读策略 |

## 多阶段构建

### Backend Dockerfile

```dockerfile
# 阶段 1：Maven 构建
FROM maven:3.9.6-eclipse-temurin-17 AS build
# 阶段 2：JRE 运行
FROM eclipse-temurin:17-jre
ENV SPRING_PROFILES_ACTIVE=docker
```

### Frontend Dockerfile（H5 / Admin 通用模式）

```dockerfile
# 阶段 1：Node.js 构建
FROM node:20-alpine AS build
# 阶段 2：Nginx 托管静态文件
FROM nginx:1.25-alpine
```

## 启动顺序

Docker Compose 通过 `depends_on` + `healthcheck` 保证启动顺序：

```
mysql (healthy) → xxl-job-admin
mysql (healthy) + redis (healthy) + minio (healthy) + rabbitmq (healthy) → backend
backend (healthy) → admin, h5
minio (healthy) → minio-init
```

## 数据持久化

所有有状态服务使用 Docker Named Volumes：

```yaml
volumes:
  mysql-data:     # MySQL 数据文件
  redis-data:     # Redis AOF 持久化
  minio-data:     # MinIO 对象存储文件
  rabbitmq-data:  # RabbitMQ 消息和配置
```

## 常用运维命令

```bash
# 查看服务状态
docker compose ps

# 查看后端日志
docker compose logs -f backend

# 重启单个服务
docker compose restart backend

# 重新构建并启动
docker compose up -d --build backend

# 停止所有服务
docker compose down

# 停止并删除数据卷（危险！）
docker compose down -v
```

## 生产环境建议

1. **配置文件**：使用 `SPRING_PROFILES_ACTIVE=prod`，配置 `application-prod.yml`
2. **文件域名**：`FILE_DOMAIN_MINIO` 配置为 CDN 或反向代理域名
3. **密码安全**：所有默认密码必须修改
4. **日志**：配置日志收集（ELK / Loki）
5. **监控**：Actuator 仅暴露 health 端点，按需开放 metrics
6. **HTTPS**：Nginx 配置 SSL 证书
