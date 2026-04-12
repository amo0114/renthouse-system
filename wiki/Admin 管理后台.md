# Admin 管理后台

## 概述

Admin 管理后台是面向平台管理员的桌面端 Web 应用，基于 Vue 3 + Vite + Element Plus 构建，提供数据看板、用户管理、房源审核、合同管理、账单管理、报修工单和系统配置等功能。

## 技术选型

| 技术 | 版本 | 用途 |
|------|------|------|
| Vue 3 | 3.5 | UI 框架 |
| Vite | 7.2 | 构建工具 |
| Element Plus | 2.13 | 桌面端 UI 组件库 |
| Pinia | 3.0 | 状态管理 |
| ECharts | 6.0 | 数据看板图表 |
| @vueuse/core | 14.1 | 暗黑模式等工具 |
| NProgress | 0.2 | 页面加载进度条 |

## 项目结构

```
admin/src/
├── api/              # API 请求层（11 个模块）
├── components/       # 全局组件（DictSelect/DictTag/Pagination/SearchForm）
├── layout/           # 管理端布局
│   ├── index.vue     # 主布局（侧边栏 + 导航 + 内容区）
│   └── components/   # Sidebar/Navbar/Breadcrumb/TagsView/AppMain
├── router/           # 路由配置
├── stores/           # Pinia 状态
├── styles/           # 全局样式
├── utils/            # 工具函数
└── views/            # 页面视图
```

## 布局结构

```
┌──────────────────────────────────────────┐
│  Navbar（顶部导航栏 + 用户信息）           │
├────────┬─────────────────────────────────┤
│        │  Breadcrumb（面包屑导航）         │
│        ├─────────────────────────────────┤
│ Side   │  TagsView（标签页导航）           │
│ bar    ├─────────────────────────────────┤
│        │                                 │
│ 菜单   │  AppMain（路由视图）              │
│        │                                 │
│        │                                 │
└────────┴─────────────────────────────────┘
```

- **Sidebar**：左侧可折叠导航菜单，支持递归菜单渲染（`SidebarItem`）
- **Navbar**：顶部导航栏，包含面包屑、全屏切换、用户信息
- **TagsView**：标签页式页面导航，支持右键菜单（关闭/刷新）
- **AppMain**：内容区域，通过 `router-view` + `keep-alive` 渲染页面

## 路由与页面

| 菜单 | 路由 | 页面 | 图标 |
|------|------|------|------|
| 数据看板 | `/dashboard` | 统计概览 + 趋势图表 | DataLine |
| 用户管理 | `/user/index` | 用户列表 + 状态管理 | User |
| 用户详情 | `/user/detail/:id` | 用户详细信息（隐藏菜单） | - |
| 房源列表 | `/house/index` | 所有房源管理 | List |
| 房源审核 | `/house/audit` | 待审核房源队列 | Document |
| 房源详情 | `/house/detail/:id` | 房源详细信息（隐藏菜单） | - |
| 合同管理 | `/agreement/index` | 合同列表 + 强制解约 | Document |
| 合同详情 | `/agreement/detail/:id` | 合同详细信息（隐藏菜单） | - |
| 账单管理 | `/bill/index` | 账单列表 + 核销/作废 | Money |
| 报修管理 | `/repair/index` | 报修工单列表 | Tools |
| 预约管理 | `/appointment/index` | 预约列表 | Calendar |
| 字典管理 | `/system/dict` | 数据字典 CRUD | Collection |
| 操作日志 | `/system/log` | 系统操作日志查看 | Tickets |
| 登录页 | `/login` | 管理员登录（独立布局） | - |
| 404 页 | `/404` | 错误页面 | - |

## 管理端 API

| API 模块 | 对应后端路径 | 功能 |
|----------|-------------|------|
| `auth.js` | `/auth/*` | 管理员登录/登出 |
| `dashboard.js` | `/admin/dashboard/*` | 统计概览 + 趋势数据 |
| `user.js` | `/admin/user/*` | 用户 CRUD + 状态管理 |
| `house.js` | `/admin/house/*` | 房源列表 + 审核 + 下架 |
| `agreement.js` | `/admin/agreement/*` | 合同管理 + 强制解约 + 导出 |
| `bill.js` | `/admin/bill/*` | 账单管理 + 核销 + 作废 |
| `appointment.js` | `/admin/appointment/*` | 预约列表查看 |
| `repair.js` | `/admin/repair/*` | 报修工单列表 |
| `dict.js` | `/dict/*` | 字典数据 |
| `log.js` | `/admin/log/*` | 操作日志 |
| `file.js` | `/file/*` | 文件上传 |

## 状态管理

| Store | 职责 |
|-------|------|
| `useAppStore` | 侧边栏折叠、暗黑模式（`useDark`）、TagsView 管理 |
| `useUserStore` | 管理员认证（强制 role===1）、Token 管理 |

## 全局组件

| 组件 | 用途 |
|------|------|
| `DictSelect` | 字典下拉选择器（自动加载字典数据） |
| `DictTag` | 字典标签显示（自动匹配样式） |
| `Pagination` | 统一分页组件 |
| `SearchForm` | 搜索表单封装 |

## 与 H5 的主要差异

| 方面 | H5 移动端 | Admin 管理端 |
|------|----------|-------------|
| UI 框架 | Vant 4 | Element Plus 2 |
| 布局 | 底部 TabBar | 侧边栏 + TagsView |
| 角色 | 租客 + 房东 | 仅管理员 |
| AI 助手 | 有（完整 SSE 流式） | 无 |
| WebSocket | 有（实时聊天） | 无 |
| TypeScript | 部分（AI 模块） | 纯 JavaScript |
| 自动导入 | 有（unplugin） | 无（手动导入） |
| 开发端口 | 5173 | 3000 |
