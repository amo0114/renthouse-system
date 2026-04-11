# RentHouse

> 一个前后端分离的租房管理系统 Monorepo，包含 `h5/`、`admin/`、`backend/` 三个应用。

本 README 只描述当前仓库里已经存在的代码、配置和文档。未完成或未落地的内容放在文末 TODO，不作为现有能力承诺。

## 项目概览

- H5 移动端：面向租客和房东的移动端界面，目录见 [h5/](h5/)
- Admin 管理后台：面向平台管理员的后台系统，目录见 [admin/](admin/)
- Backend：基于 Spring Boot 3.4 的后端服务，目录见 [backend/](backend/)
- 基础设施：`MySQL`、`Redis`、`RabbitMQ`、`MinIO`、`XXL-JOB`
- 扩展能力：`WebSocket` 实时通知、`SSE` AI 流式响应、高德地图接口接入

## 当前已实现的主要功能

### H5 移动端

- 登录、注册、个人中心
- 房源列表、房源详情、收藏、浏览历史
- 城市选择、地理定位、附近房源、地图输入提示/逆地理编码
- 房东发布房源、我的房源、预约管理
- 预约看房：创建预约、查看详情、房东处理预约
- 合同流程：租客发起、房东审批、租客/房东手写签名
- 账单流程：租客账单列表、房东收款明细、收入统计
- 报修申请与报修列表
- 站内消息、即时聊天
- AI 助手：会话管理、SSE 流式输出、房源卡片、工具调用

说明：

- 当前房源详情页是图片轮播加位置周边信息，不是 VR 看房。
- 当前账单“支付”属于业务内模拟支付/核销流程，不代表已接入第三方支付网关。

### Admin 管理后台

- 工作台
- 用户管理
- 房源管理
- 待审核房源
- 合同管理
- 账单管理
- 预约管理
- 报修管理
- 字典管理
- 操作日志

说明：

- 当前后台存在数据看板、字典管理、操作日志页面。
- 根仓库里没有独立的“系统监控”页面实现，不建议在 README 里写成已具备完整监控中心。

### Backend 服务

- REST API
- Knife4j 接口文档
- WebSocket 通知通道：`/ws/notify`
- AI 流式接口：`/ai/stream/v2`
- RabbitMQ 延迟消息 + XXL-JOB 兜底扫描
- MinIO 文件上传
- 高德地图相关接口

## 仓库结构

```text
rentHouse-admin-h5-backend/
├── admin/                  # Vue 3 + Element Plus 管理后台
├── backend/                # Spring Boot 3.4 后端
├── h5/                     # Vue 3 + Vant H5 移动端
├── deploy/                 # Nginx 配置、SQL 脚本
├── docs/                   # 设计说明、方案文档、面试整理
├── wiki/                   # 面向项目阅读的详细文档
├── docker-compose.yml      # 开发/体验环境编排
└── docker-compose.prod.yml # 生产部署编排
```

## 技术栈

### 后端

- Java 17
- Spring Boot 3.4.0
- MyBatis-Plus 3.5.15
- Sa-Token 1.44.0
- Redis + Redisson 3.31.0
- RabbitMQ
- MinIO 8.6.0
- XXL-JOB 2.4.0
- Spring AI 1.1.2
- Knife4j 4.5.0

### 前端

- Vue 3.5
- Vite 7
- Vant 4
- Element Plus 2.13
- Pinia 3
- Vue Router 4
- Axios 1.13
- ECharts 6

## 快速开始

### 环境要求

| 工具 | 版本要求 |
|------|----------|
| JDK | 17+ |
| Maven | 3.9+ |
| Node.js | 20.19+ 或 22.12+ |
| npm | 10+ |
| Docker | 24+ |
| Docker Compose | v2 |

### 方式一：Docker Compose 启动

这是当前仓库最可信、最少依赖本地环境差异的启动方式。

```bash
git clone https://github.com/amo0114/renthouse-system.git rentHouse-admin-h5-backend
cd rentHouse-admin-h5-backend

cp .env.example .env

docker compose up -d
```

启动后可访问：

| 服务 | 地址 |
|------|------|
| H5 移动端 | http://localhost:8082 |
| Admin 管理端 | http://localhost:8081 |
| 后端 API | http://localhost:18080 |
| Knife4j | http://localhost:18080/doc.html |
| MinIO Console | http://localhost:9001 |
| RabbitMQ 管理台 | http://localhost:15672 |
| XXL-JOB Admin | http://localhost:9100/xxl-job-admin |

默认账号说明：

- Admin 默认管理员来自 [deploy/sql/rent_house_seed.sql](deploy/sql/rent_house_seed.sql)：`admin` / `Admin@123456`
- RabbitMQ 默认账号取决于 `.env`，示例值为 `guest` / `guest`
- MinIO 默认账号取决于 `.env`，示例值为 `minioadmin` / `minioadmin`
- XXL-JOB Admin 默认通常为 `admin` / `123456`，如镜像或初始化策略变更请以运行结果为准

### 方式二：前端本地开发

H5：

```bash
cd h5
npm install
npm run dev
```

Admin：

```bash
cd admin
npm install
npm run dev
```

默认端口：

- H5：`http://localhost:5173`
- Admin：`http://localhost:3000`
- Backend：`http://localhost:8080`

### 后端本地开发说明

当前仓库的 [backend/src/main/resources/application.yml](backend/src/main/resources/application.yml) 默认激活 `dev` profile，而 [backend/src/main/resources/application-dev.yml](backend/src/main/resources/application-dev.yml) 中使用的是作者本地局域网地址与密码配置，不适合直接照搬到所有机器。

如果你要本地直启后端，有两种做法：

1. 先按你的机器环境修改 `application-dev.yml`
2. 或者改用 `docker` profile，并补齐 `.env` 对应的环境变量

更详细的步骤见：

- [wiki/环境搭建与本地运行.md](wiki/环境搭建与本地运行.md)
- [wiki/环境变量配置说明.md](wiki/环境变量配置说明.md)

## 文档索引

如果你只想快速了解项目，先看这些文档：

- [wiki/Home.md](wiki/Home.md)
- [wiki/环境搭建与本地运行.md](wiki/环境搭建与本地运行.md)
- [wiki/系统架构总览.md](wiki/系统架构总览.md)
- [wiki/H5 移动端.md](<wiki/H5 移动端.md>)
- [wiki/Admin 管理后台.md](<wiki/Admin 管理后台.md>)
- [wiki/AI 智能助手模块.md](<wiki/AI 智能助手模块.md>)
- [wiki/消息队列与定时任务.md](wiki/消息队列与定时任务.md)
- [wiki/Docker 部署指南.md](<wiki/Docker 部署指南.md>)

## 真实性说明

为了避免 README 与代码脱节，这里明确几个边界：

- 当前仓库没有提供可直接访问的在线演示地址。
- 当前仓库没有 `LICENSE` 文件，因此不应在 README 里声称“本项目基于 MIT 协议开源”。
- 当前仓库能证实“手写签名合同”“模拟支付/核销”“AI 助手”“聊天”“地图接口接入”等能力。
- 当前仓库没有证据支持“VR 看房”“微信小程序端”“完整监控中心”“真实支付网关已接入”等能力已完成。

## TODO

- [ ] 补充根 README 的界面截图
- [ ] 补充一套可直接复制的后端本地启动示例命令
- [ ] 补充测试命令与最小验证流程
- [ ] 明确仓库 License
- [ ] 如果后续真的上线公开演示，再补充演示地址
- [ ] 如果后续真的实现 VR 看房、真实支付或小程序端，再写入 README

## 贡献

欢迎提交 Issue 或 Pull Request。

提交前建议先阅读：

- [wiki/Git 工作流与提交规范.md](<wiki/Git 工作流与提交规范.md>)
- [wiki/API 接口规范.md](<wiki/API 接口规范.md>)

## License

当前仓库未附带 `LICENSE` 文件。
