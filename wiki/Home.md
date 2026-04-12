# 此心安处 · 租房管理平台

**RentHouse** 是一套面向房东、租客和平台管理员的全栈租房管理系统，覆盖房源发布、在线看房预约、合同签署、账单缴费、报修工单、实时聊天和 AI 智能助手等核心业务流程。

## 功能亮点

- **三端覆盖** — H5 移动端（租客 + 房东）、Admin 管理后台、Spring Boot API
- **AI 智能助手** — 基于 Spring AI + DeepSeek，支持 SSE 流式对话、Tool Calling、多角色 Prompt
- **实时通讯** — WebSocket 即时消息推送，离线消息补偿
- **异步可靠** — RabbitMQ 延迟消息 + XXL-JOB 兜底扫描，确保超时状态自动流转
- **Docker 一键部署** — 9 个服务通过 docker-compose 一键拉起

## 仓库结构

```
rentHouse-admin-h5-backend/
├── backend/          # Spring Boot 3.4 API 服务（Java 17）
├── admin/            # Vue3 + Element Plus 管理后台
├── h5/               # Vue3 + Vant 4 移动端
├── docs/             # 设计文档
├── deploy/           # 部署脚本与 SQL
└── docker-compose.yml
```

## 系统架构概览

```mermaid
graph TB
    subgraph 前端
        H5[H5 移动端<br/>Vue3 + Vant]
        Admin[Admin 管理端<br/>Vue3 + Element Plus]
    end

    subgraph 网关层
        Nginx[Nginx 反向代理]
    end

    subgraph 后端服务
        API[Spring Boot 3.4<br/>REST API]
        WS[WebSocket<br/>实时通讯]
        SSE[SSE<br/>AI 流式响应]
    end

    subgraph 中间件
        MySQL[(MySQL 8.4)]
        Redis[(Redis 7.2)]
        RabbitMQ[RabbitMQ<br/>延迟消息]
        MinIO[MinIO<br/>对象存储]
    end

    subgraph 外部服务
        XXL[XXL-JOB<br/>定时任务]
        Amap[高德地图 API]
        LLM[SiliconFlow<br/>DeepSeek LLM]
    end

    H5 --> Nginx
    Admin --> Nginx
    Nginx --> API
    Nginx --> WS
    Nginx --> SSE
    API --> MySQL
    API --> Redis
    API --> RabbitMQ
    API --> MinIO
    API --> XXL
    API --> Amap
    SSE --> LLM
```

## 快速导航

| 分类 | 页面 |
|------|------|
| **快速开始** | [[环境搭建与本地运行]] · [[环境变量配置说明]] |
| **系统架构** | [[系统架构总览]] · [[数据库设计]] · [[消息队列与定时任务]] · [[技术栈说明]] |
| **后端模块** | [[认证与用户系统]] · [[房源管理模块]] · [[合同与账单模块]] · [[预约看房模块]] · [[报修工单模块]] · [[即时通讯模块]] · [[AI 智能助手模块]] · [[地图与通知模块]] |
| **前端应用** | [[H5 移动端]] · [[Admin 管理后台]] |
| **运维部署** | [[Docker 部署指南]] · [[XXL-JOB 定时任务配置]] · [[常见问题排查]] |
| **开发规范** | [[Git 工作流与提交规范]] · [[API 接口规范]] |
