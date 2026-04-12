# Git 工作流与提交规范

## 分支策略

| 分支 | 用途 | 保护 |
|------|------|------|
| `main` | 生产/发布分支 | 保护分支，仅通过 PR 合并 |
| `develop` | 开发主线 | 日常开发基准 |
| `feature/*` | 功能开发 | 从 develop 创建，完成后合并回 develop |
| `fix/*` | 缺陷修复 | 从 develop 创建 |
| `hotfix/*` | 紧急修复 | 从 main 创建，同时合并到 main 和 develop |

## 工作流程

```mermaid
gitgraph
    commit id: "init"
    branch develop
    checkout develop
    commit id: "dev-1"
    branch feature/house-module
    checkout feature/house-module
    commit id: "feat-1"
    commit id: "feat-2"
    checkout develop
    merge feature/house-module id: "PR #1"
    commit id: "dev-2"
    checkout main
    merge develop id: "Release v1.0"
```

1. 从 `develop` 创建 `feature/xxx` 或 `fix/xxx` 分支
2. 在功能分支上开发和提交
3. 创建 Pull Request 到 `develop`
4. Code Review 通过后合并
5. 定期将 `develop` 合并到 `main` 进行发布

## 提交规范 (Conventional Commits)

### 格式

```
<type>(<scope>): <subject>

<body>

<footer>
```

### Type 类型

| 类型 | 说明 | 示例 |
|------|------|------|
| `feat` | 新功能 | `feat(house): 添加房源收藏功能` |
| `fix` | 缺陷修复 | `fix(bill): 修复账单金额计算精度问题` |
| `docs` | 文档变更 | `docs: 更新 README 部署说明` |
| `style` | 代码格式（不影响逻辑） | `style: 格式化代码缩进` |
| `refactor` | 重构（非新功能非修复） | `refactor(auth): 重构登录流程` |
| `perf` | 性能优化 | `perf(house): 优化房源列表查询` |
| `test` | 测试 | `test(ai): 添加 AI 对话单元测试` |
| `chore` | 构建/工具变更 | `chore: 升级 Spring Boot 版本` |

### Scope 范围

建议使用后端模块名或前端应用名：

- 后端：`auth`, `house`, `agreement`, `bill`, `appointment`, `repair`, `chat`, `ai`, `admin`, `map`, `message`
- 前端：`h5`, `admin`
- 基础设施：`docker`, `ci`, `deps`

### 示例

```
feat(ai): 实现 SSE v2 流式对话协议

- 新增结构化事件格式（message.start/part.delta/done）
- 支持多种 Part 类型混合输出
- 添加 Nginx 代理缓冲配置说明

Closes #24
```

## PR 规范

- PR 标题遵循 Conventional Commits 格式
- 描述中说明改动内容和测试方法
- 关联相关 Issue（`Closes #xx`）
- 确保 CI 通过（如已配置）
