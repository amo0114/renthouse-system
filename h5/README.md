# Rent House H5 (租房助手)

这是一个基于 Vue 3 栈开发的现代化**移动端租房平台**。项目采用 H5 技术栈，旨在为用户提供便捷的找房、看房、签约及租后服务体验。

## 📖 项目简介

`Rent House H5` 是一个全功能的租房解决方案，覆盖了从房源搜索到租后维护的全流程。它不仅服务于租客，也包含了房东端的基本管理功能。项目采用响应式设计，适配主流移动端浏览器，提供接近原生应用的流畅体验。

## ✨ 核心功能

- 🔍 **房源检索**：支持多条件筛选（区域、租金、户型等），快速锁定心仪房源。
- 📱 **在线预约**：一键预约看房，系统化管理看房行程。
- 📑 **电子合同**：支持在线查看租房协议，实现无纸化签约。
- 💰 **账单管理**：清晰展示每月房租、水电气费账单，支持历史记录查询。
- 🛠 **报修服务**：租后遇到设施损坏？在线提交报修申请，实时跟进维修进度。
- 💬 **在线聊天**：WebSocket 实时消息推送，支持离线补发。
- 👤 **个人中心**：集成收藏夹、预约记录、合同管理、账单缴纳等核心模块。
- 🏠 **房东端集成**：房东可以管理名下房源，查看租客预约及处理报修。

## 🌟 项目特色

- **技术领先**：全量使用 Vue 3 Composition API (Script Setup)，代码结构清晰。
- **极致性能**：基于 Vite 构建，利用异步组件和路由懒加载，确保极速的页面加载。
- **UI 精美**：深度定制 Vant 4 组件库，遵循 Material Design 设计原则，视觉体验优雅。
- **自动适配**：集成 `postcss-px-to-viewport`，完美适配各种屏幕尺寸的手机。
- **自动化开发**：配置 `unplugin` 系列插件，实现组件与 API 的自动引入，提升开发效率。

## 🛠 技术栈

- **核心框架**: [Vue 3](https://vuejs.org/) (Composition API)
- **构建工具**: [Vite 7](https://vitejs.dev/)
- **路由管理**: [Vue Router 4](https://router.vuejs.org/)
- **状态管理**: [Pinia](https://pinia.vuejs.org/)
- **UI 组件库**: [Vant 4](https://vant-ui.github.io/vant/#/zh-CN)
- **HTTP 请求**: [Axios](https://axios-http.com/)
- **CSS 预处理**: Sass / SCSS
- **移动端适配**: postcss-px-to-viewport-8-plugin

## 🚀 快速开始

### 1. 安装依赖
```bash
npm install
```

### 2. 启动开发服务器
```bash
npm run dev
```

### 3. 打包构建
```bash
npm run build
```

## 📂 目录结构
```text
src/
├── api/                # API 接口管理 (auth, house, bill等)
├── assets/             # 静态资源 (图片, 图标等)
├── components/         # 公共组件 (business业务组件, common通用组件)
├── usecases/           # 业务用例层 (封装 API + adapter)
├── hooks/              # 组合式函数 (Composables)
├── router/             # 路由配置 (基于页面功能模块划分)
├── stores/             # Pinia 状态管理 (user, app等)
├── styles/             # 全局样式 (variables, reset, common)
├── utils/              # 工具函数 (request拦截器, format格式化)
├── views/              # 页面视图
│   ├── home/           # 首页 (推荐与搜索)
│   ├── guide/          # 租房须知详情
│   ├── house/          # 房源 (列表筛选、详情展示)
│   ├── login/          # 认证 (登录、注册)
│   ├── appointment/    # 预约 (看房记录)
│   ├── agreement/      # 协议 (合同管理)
│   ├── bill/           # 账单 (费用缴纳)
│   ├── repair/         # 报修 (物业维护)
│   └── user/           # 我的 (个人中心)
```

## 📝 开发规范

### 1. Git 分支管理
本项目严格遵循以下 Git 分支模型：

| 分支类型 | 命名规则        | 示例              | 说明         |
| -------- | --------------- | ----------------- | ------------ |
| 主分支   | main            | main              | 生产环境代码 |
| 开发分支 | develop         | develop           | 开发主线     |
| 功能分支 | feature/功能名  | feature/user-auth | 新功能开发   |
| 修复分支 | hotfix/问题描述 | hotfix/login-bug  | 紧急修复     |
| 发布分支 | release/版本号  | release/v1.0.0    | 版本发布     |

### 2. 提交信息规范 (Commit Convention)
提交格式：`<type>(<scope>): <subject>`

- `feat`: 新功能
- `fix`: 修复Bug
- `docs`: 文档更新
- `style`: 代码格式
- `refactor`: 重构
- `chore`: 构建/工具更新

### 3. 认证与失效处理
- 当接口返回 401/403 或业务码 `TOKEN_INVALID` 时，前端会清理本地登录信息并跳转登录页。

## 📄 License
MIT
