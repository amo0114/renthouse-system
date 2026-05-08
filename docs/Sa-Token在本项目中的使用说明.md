# Sa-Token 在本项目中的使用说明

> 适用范围：`rentHouse-ai-sse-worktree` 当前仓库代码  
> 目标：用于毕业答辩、项目汇报、代码讲解  
> 说明：本文只描述当前项目里已经落地的 `Sa-Token` 使用方式，不写泛化教程。

## 1. 一句话定位

本项目使用 `Sa-Token` 作为后端统一的认证鉴权方案，负责：

- 用户登录态管理
- Token 生成与校验
- 角色控制
- 多端登录控制
- `SSE` 和 `WebSocket` 场景下的身份识别

它在本项目里不是“挂了一个依赖”，而是真正参与了登录、接口访问控制、管理端角色校验、聊天连接认证和 AI 流式接口鉴权。

---

## 2. 为什么项目选择 Sa-Token

如果老师问“为什么不用 Spring Security”，你可以这样回答：

> 这个项目更偏业务型系统，认证需求主要是 Token 登录、角色控制、多端登录和接口拦截。`Sa-Token` 相对更轻量，接入成本更低，上手更快，尤其适合当前这种前后端分离项目。对当前项目来说，它已经足够覆盖登录、登出、刷新 Token、角色校验、WebSocket 鉴权和 SSE 接口鉴权这些需求。

项目当前对 `Sa-Token` 的使用重点不是复杂权限表达式，而是：

- 登录态统一管理
- `ADMIN / LANDLORD / TENANT` 角色划分
- 前后端 `Bearer Token` 协议统一
- 特殊连接场景处理

---

## 3. 当前项目里的 Sa-Token 配置

### 3.1 基础读取策略

在 `backend/src/main/resources/application.yml` 中，项目明确规定：

- 只从 `Header` 读取 Token
- 不从 `Body` 读取
- 不从 `Cookie` 读取

对应配置是：

```yml
sa-token:
  is-read-body: false
  is-read-header: true
  is-read-cookie: false
```

这样做的目的很明确：

- 避免 Cookie 残留导致跨端鉴权混乱
- 统一前后端协议，所有请求都按 `Authorization: Bearer <token>` 传递

### 3.2 Token 行为配置

在 `application-dev.yml` 和 `application-docker.yml` 中，核心配置如下：

```yml
sa-token:
  token-name: Authorization
  timeout: 604800
  active-timeout: -1
  is-concurrent: true
  is-share: false
  token-prefix: Bearer
  is-log: false
  max-login-count: 3
```

这些配置在本项目中的实际含义是：

- `token-name: Authorization`
  - Token 放在 `Authorization` 请求头中
- `token-prefix: Bearer`
  - 前端按 Bearer 格式携带
- `timeout: 604800`
  - Token 默认有效期 7 天
- `active-timeout: -1`
  - 不启用“无操作超时”
- `is-concurrent: true`
  - 允许同一账号并发登录
- `is-share: false`
  - 不同设备不共享同一个 Token
- `max-login-count: 3`
  - 同一账号最多允许 3 个设备同时在线

这说明本项目不是“单设备单登录”的最简单配置，而是支持多端登录控制。

---

## 4. 登录流程里 Sa-Token 是怎么工作的

### 4.1 登录入口

登录接口在：

- `AuthController#login`
- 业务逻辑在 `AuthServiceImpl#login`

### 4.2 登录主流程

当前项目的登录流程可以概括为：

1. 接收用户名和密码
2. 检查 Redis 中是否存在账号锁定标记
3. 查询用户并校验密码
4. 检查用户状态是否可用
5. 根据请求头 `X-Device-Type` 识别登录设备
6. 调用 `StpUtil.login(user.getId(), device)` 完成登录
7. 把用户对象写入 Sa-Token Session
8. 返回 `token + tokenExpire + userInfo`

### 4.3 登录成功后返回什么

登录返回对象是 `LoginVO`，包含：

- `token`
- `tokenExpire`
- `userInfo`

也就是说，前端登录成功后会拿到：

- 当前访问令牌
- 令牌过期时间戳
- 当前用户信息

### 4.4 用户信息为什么要写入 Session

项目在登录后执行了：

```java
StpUtil.getSession().set("user", user);
```

这样做的好处是：

- 后续业务里可以直接从 Session 读取用户对象
- `UserContext` 可以快速获取当前用户角色、用户名等信息
- 少量场景下可以减少重复查库

---

## 5. 设备维度登录控制

本项目的一个比较实用的点，是登录时区分设备类型。

在 `AuthServiceImpl#getDeviceType()` 中，设备来源优先级是：

1. 先读请求头 `X-Device-Type`
2. 如果没有，再根据 `User-Agent` 粗略判断

支持的设备标识有：

- `PC`
- `APP`
- `H5`
- `MINI`

结合 `Sa-Token` 的配置：

- 允许并发登录
- 不共享 Token
- 限制最多 3 个设备

可以理解为：

> 同一个账号可以在多个端登录，但每个端拿到的是独立 Token，不会所有端共用一个 Token。

这对 H5、后台、移动设备并存的业务场景是合理的。

---

## 6. 路由拦截是怎么做的

### 6.1 全局拦截器

项目通过 `SaTokenConfig` 注册了统一拦截器：

- 所有请求默认进入拦截链
- 白名单路径不需要登录
- 非白名单路径统一执行 `StpUtil.checkLogin()`

### 6.2 当前白名单的大致范围

当前代码里无需登录即可访问的主要路径包括：

- `/auth/login`
- `/auth/register`
- 字典公开接口
- 地图公开接口
- 房源公开浏览接口
- 文档与健康检查接口

这说明项目采用的是：

> 默认保护，白名单放行

而不是“接口上零散判断是否登录”。

### 6.3 管理端角色限制

除了全局登录拦截，`SaTokenConfig` 还统一对：

- `/admin/**`

执行：

```java
StpUtil.checkRole("ADMIN");
```

这意味着：

- 进入管理端接口不仅要已登录
- 还必须具备 `ADMIN` 角色

---

## 7. 角色体系是如何接到 Sa-Token 上的

项目中的角色枚举是：

- `ADMIN`
- `LANDLORD`
- `TENANT`

在 `SaTokenStpInterface` 中，项目实现了 `StpInterface`，负责把业务角色映射为 Sa-Token 可识别的角色字符串。

核心逻辑是：

- 从当前用户上下文或数据库拿到 `SysUser`
- 读取用户角色枚举
- 映射成：
  - `ADMIN`
  - `LANDLORD`
  - `TENANT`

### 7.1 一个重要事实

当前项目的 `getPermissionList()` 返回的是空列表。

这意味着：

- 目前项目主要使用的是“角色控制”
- 还没有做细粒度“权限点控制”

换句话说，当前鉴权模型是：

> 以登录态 + 角色判断为主，而不是 RBAC 里的权限点矩阵。

这个点答辩时反而是加分项，因为它说明你知道当前实现边界在哪里。

---

## 8. 业务代码里怎么获取当前用户

项目里没有大量在业务代码中直接散写 `StpUtil`，而是封装了一个 `UserContext` 工具类。

它提供了这些能力：

- `getUserId()`
- `getRequiredUserId()`
- `getUser()`
- `getRequiredUser()`
- `getRole()`
- `isAdmin()`
- `isLandlord()`
- `isTenant()`
- `getToken()`

### 8.1 为什么要封装 `UserContext`

这样做的好处有：

- 业务层代码更简洁
- 降低对 `StpUtil` 的直接耦合
- 能统一表达“当前登录用户”的概念

### 8.2 项目里的一个设计细节

`UserContext` 的注释明确说明：

- 它没有自己维护 `ThreadLocal`
- 而是直接基于 `Sa-Token Session` 获取数据

这能减少线程复用脏数据的问题。

不过它也明确提醒：

- 异步线程中不能直接依赖当前登录上下文
- 需要显式传递 `userId`

这个点在 AI 的流式线程里就体现得很明显。

---

## 9. 接口级角色校验还有哪些用法

除了 `/admin/**` 的全局角色判断，项目里还在部分接口上使用了注解方式：

- `@SaCheckRole("ADMIN")`

例如：

- `AdminBillController`
- `AdminAgreementController`
- `AdminLogController`
- `SysDictController`

这说明项目里同时存在两层保护：

1. 路由级统一保护
2. 控制器级显式角色保护

这种做法的好处是：

- 管理端整体被保护住
- 个别关键接口又能在代码层显式体现权限要求

---

## 10. 前端是怎么携带 Token 的

### 10.1 Admin 管理端

`admin/src/utils/request.js` 的请求拦截器会自动把 Token 拼到：

```http
Authorization: Bearer <token>
```

同时它还做了两件事：

- 给请求保存 `_tokenSnapshot`
- 当返回 401 时，对比“当前 token”和“请求发出时的 token”是否一致

这个细节很实用，因为：

- 如果用户刚刷新了新 token，旧请求回来 401 时，不应该把新 token 也一起清掉

### 10.2 H5 端

`h5/src/utils/request.js` 也是一样的 Bearer 方案，并额外带了：

```http
X-Device-Type: H5
```

这样后端登录时就能识别当前设备是 H5。

### 10.3 AI SSE 请求

H5 的 AI 流式客户端 `h5/src/modules/ai/infra/sseClient.ts` 在 `fetch` 发起 `SSE` 请求时，也会显式带：

```http
Authorization: Bearer <token>
Accept: text/event-stream
```

这说明项目里的登录态不是只覆盖普通 Axios 请求，而是覆盖到了流式请求。

---

## 11. SSE 场景下 Sa-Token 是怎么特殊处理的

这是本项目里最值得讲的一个 `Sa-Token` 亮点。

### 11.1 为什么 SSE 不能按普通接口直接处理

`SSE` 请求和普通 REST 请求不完全一样：

- 它是长连接
- 会经历异步派发
- 一些依赖请求线程上下文的逻辑在异步阶段可能失效

如果直接按普通接口一样拦截，可能会出现：

- 异步线程里拿不到请求上下文
- 前端误把鉴权失败当成“空流”

### 11.2 当前项目的处理方式

在 `SaTokenConfig` 里，项目专门封装了 `SaInterceptorAsyncGuard`，做了三件事：

1. 普通 `REQUEST` 阶段仍然正常执行登录校验
2. `ASYNC + SSE` 阶段直接短路放行
3. 如果 `SSE` 鉴权失败，直接返回真实 HTTP `401`

### 11.3 为什么要返回真实 401

普通接口里，项目统一异常处理会返回：

- HTTP 200
- 业务码 `code=401`

但 `SSE` 不适合这样做，因为前端流式客户端需要在 HTTP 层直接知道连接失败。

所以这里的策略是：

- 普通 REST：走统一 JSON 业务错误契约
- SSE：登录失败时走真实 HTTP 401

这也是为什么 H5 的 `sseClient.ts` 里会显式判断 `response.ok`。

### 11.4 一个容易混淆的点

仓库里的旧文档里曾出现过：

- `/ai/stream/**` 走白名单

但当前代码已经不是这种方案了。  
现在真实实现是：

- `/ai/stream` 不再放在白名单
- 而是在 `REQUEST` 阶段正常鉴权，在 `ASYNC` 阶段短路

答辩时应以当前代码为准。

---

## 12. WebSocket 场景下 Sa-Token 是怎么用的

聊天和通知使用的是 `WebSocket`，入口处理器是：

- `NotifyWebSocketHandler`

### 12.1 建连时如何鉴权

项目的 WebSocket URL 约定是：

```text
ws://host/ws/notify?token=xxx
```

建连后会：

1. 从 Query 参数中取出 `token`
2. 调用 `StpUtil.getLoginIdByToken(token)`
3. 解析出当前用户 ID

如果失败：

- 直接关闭连接

### 12.2 为什么 WebSocket 不走 Bearer Header

HTTP 请求里携带 Bearer Header 很自然，但 WebSocket 握手阶段前端使用 Query 参数通常更方便。  
因此当前项目选择了：

- REST / SSE：`Authorization: Bearer`
- WebSocket：`?token=xxx`

这并不冲突，而是不同协议场景下的合理实现。

---

## 13. 项目里异常和失效状态是怎么处理的

在 `GlobalExceptionHandler` 中，项目对 `Sa-Token` 的异常做了统一翻译。

### 13.1 未登录异常

对 `NotLoginException`，项目会根据不同类型返回不同提示：

- 未提供 token
- token 无效
- token 过期
- 被顶下线
- 被踢下线

一个很实用的细节是：

> 当 Redis 中 token 过期后被清理，Sa-Token 可能返回的是 `INVALID_TOKEN`，而不一定是 `TOKEN_TIMEOUT`。

项目已经在异常处理里兼容了这一点。

### 13.2 权限和角色异常

- `NotPermissionException` -> 403
- `NotRoleException` -> 403

说明项目在鉴权反馈上是比较清晰的：

- 未登录是未登录
- 已登录但角色不对，是权限不足

---

## 14. 当前项目里 Sa-Token 的实现特点

如果总结成几个关键特点，可以概括为：

### 特点 1：统一走 Header Bearer 协议

- 不读 Cookie
- 不读 Body
- 前后端协议统一

### 特点 2：支持多端独立 Token

- 并发登录开启
- Token 不共享
- 最多 3 个设备

### 特点 3：以角色控制为主

- `ADMIN / LANDLORD / TENANT`
- 当前没有做细粒度 permission 列表

### 特点 4：对长连接场景做了专门适配

- SSE 处理异步派发和真实 401
- WebSocket 用 token 建连识别用户

### 特点 5：业务层通过 `UserContext` 降低耦合

- 大部分业务代码通过 `UserContext` 拿当前用户，而不是散写大量 `StpUtil`

---

## 15. 当前实现的边界和可优化点

这部分答辩时也可以讲，显得你不是只会吹优点。

### 15.1 当前更偏角色控制，不是完整权限点体系

`getPermissionList()` 目前为空，说明项目更偏：

- 登录控制
- 角色控制

如果后续要升级，可以再补：

- 按菜单或接口粒度的权限点控制

### 15.2 `debugToken` 接口存在注释与配置不一致的痕迹

`AuthController` 里 `debugToken` 的注释还写着“已加入白名单”，  
但 `SaTokenConfig` 里对应白名单已经被移除。

所以当前实际应理解为：

- 调试接口存在
- 但不应作为公开白名单接口对外开放

这个点本身不影响主流程，但说明项目仍有少量文档/注释待清理。

### 15.3 前后端异常契约有双轨制

当前项目是：

- 普通 REST：业务 JSON 错误
- SSE：真实 HTTP 状态码

这是一种合理实现，但需要前端和后端都清楚约定。

---

## 16. 答辩时可以直接背的总结

如果老师让你简要介绍项目里的 `Sa-Token`，可以这样说：

> 我项目里使用 `Sa-Token` 作为统一认证鉴权方案。登录成功后通过 `StpUtil.login()` 生成 Token，前后端约定统一通过 `Authorization: Bearer <token>` 传递，后端只从 Header 读取 Token，不读 Cookie。系统支持多端并发登录但每个设备使用独立 Token，最多允许 3 个设备同时在线。接口层通过全局拦截器统一校验登录状态，管理端接口额外要求 `ADMIN` 角色。对于特殊场景，我还针对 `SSE` 做了异步派发和真实 401 处理，针对 `WebSocket` 做了 token 建连认证，所以 `Sa-Token` 在这个项目里不只是登录接口，而是贯穿了普通接口、长连接和 AI 流式接口的完整鉴权链路。

---

## 17. 最后一句评价

如果只用一句话概括本项目中的 `Sa-Token` 使用水平，可以这样写：

> 本项目对 `Sa-Token` 的使用已经超出“普通登录拦截”的层面，做到了统一 Bearer Token 协议、角色控制、多端独立 Token 管理，以及 `SSE` 和 `WebSocket` 场景下的专门适配，整体属于比较完整的业务型落地使用。
