# Rent House H5 (Vue 3 + Vite)

这是一个基于 Vue 3 + Vite + Vant 4 开发的租房 H5 移动端项目。

## 🛠 技术栈

- **核心框架**: [Vue 3](https://vuejs.org/)
- **构建工具**: [Vite](https://vitejs.dev/)
- **路由管理**: [Vue Router 4](https://router.vuejs.org/)
- **状态管理**: [Pinia](https://pinia.vuejs.org/)
- **UI 组件库**: [Vant 4](https://vant-ui.github.io/vant/#/zh-CN)
- **HTTP 请求**: [Axios](https://axios-http.com/)
- **CSS 预处理**: Sass / SCSS
- **移动端适配**: postcss-px-to-viewport-8-plugin
- **工具库**: Dayjs, Lodash-es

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
├── api/                # API 接口管理
├── assets/             # 静态资源 (图片, 图标等)
├── components/         # 公共组件
├── hooks/              # 组合式函数 (Composables)
├── router/             # 路由配置
├── stores/             # Pinia 状态管理
├── styles/             # 全局样式
├── utils/              # 工具函数 (request, format 等)
├── views/              # 页面视图
│   ├── home/           # 首页
│   ├── house/          # 房源相关 (列表, 详情)
│   ├── login/          # 登录/注册
│   ├── user/           # 用户中心
│   └── ...
├── App.vue             # 根组件
└── main.js             # 入口文件
```

## 📝 开发规范

### 1. Git 分支管理

本项目严格遵循以下 Git 分支模型：

```text
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              Git分支模型                                         │
└─────────────────────────────────────────────────────────────────────────────────┘

    main ──────●────────────────────●────────────────────●────────► 生产环境
               │                    ↑                    ↑
               │                    │                    │
               │        合并        │        合并        │
               │                    │                    │
   develop ────┼────●────●────●────┼────●────●────●────┼────────► 开发主线
               │    ↑    ↑    ↑    │    ↑    ↑    ↑    │
               │    │    │    │    │    │    │    │    │
feature/       │    │    │    │    │    │    │    │    │
  user ────────┼────┘    │    │    │    │    │    │    │
  house ───────┼─────────┘    │    │    │    │    │    │
  bill ────────┼──────────────┘    │    │    │    │    │
               │                   │    │    │    │    │
hotfix/        │                   │    │    │    │    │
  fix-xxx ─────┼───────────────────┴────┘    │    │    │
               │                             │    │    │
release/       │                             │    │    │
  v1.0 ────────┼─────────────────────────────┴────┴────┘
```

**分支命名规范**：

| 分支类型 | 命名规则        | 示例              | 说明         |
| -------- | --------------- | ----------------- | ------------ |
| 主分支   | main            | main              | 生产环境代码 |
| 开发分支 | develop         | develop           | 开发主线     |
| 功能分支 | feature/功能名  | feature/user-auth | 新功能开发   |
| 修复分支 | hotfix/问题描述 | hotfix/login-bug  | 紧急修复     |
| 发布分支 | release/版本号  | release/v1.0.0    | 版本发布     |

### 2. 提交信息规范 (Commit Convention)

提交信息必须符合以下格式：

```text
<type>(<scope>): <subject>

<body>

<footer>
```

**Type 类型**：

| 类型     | 说明      | 示例                              |
| -------- | --------- | --------------------------------- |
| feat     | 新功能    | feat(house): 添加房源发布功能     |
| fix      | 修复Bug   | fix(auth): 修复登录Token过期问题  |
| docs     | 文档更新  | docs: 更新README                  |
| style    | 代码格式  | style: 格式化代码                 |
| refactor | 重构      | refactor(user): 重构用户服务      |
| test     | 测试      | test(house): 添加房源服务单元测试 |
| chore    | 构建/工具 | chore: 更新依赖版本               |
| perf     | 性能优化  | perf(search): 优化房源搜索性能    |

## 📄 License

MIT