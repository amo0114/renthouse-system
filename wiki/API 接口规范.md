# API 接口规范

## 基础约定

### 基础 URL

| 环境 | 地址 |
|------|------|
| 本地开发 | `http://localhost:8080` |
| Docker 部署 | `http://localhost:18080` |
| API 文档 | `http://localhost:8080/doc.html` |

### 认证方式

除白名单路径外，所有接口需要在 Header 中携带 Token：

```
Authorization: Bearer <token>
```

Token 通过 `POST /auth/login` 获取，有效期 7 天。

## 统一响应格式

所有 API 返回统一的 `Result<T>` 包装：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": { ... }
}
```

### 状态码

| 代码 | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 |
| 401 | 未登录或 Token 过期 |
| 403 | 无权限 |
| 404 | 资源不存在 |
| 500 | 服务器内部错误 |

### 业务异常

业务异常通过 `BusinessException` 抛出，由 `GlobalExceptionHandler` 统一处理并返回对应的错误码和消息。

## 分页约定

### 传统分页

适用于 Admin 管理端列表：

**请求参数**：
```
pageNo=1&pageSize=10
```

**响应格式**（MyBatis-Plus `IPage`）：
```json
{
  "code": 200,
  "data": {
    "records": [...],
    "total": 100,
    "size": 10,
    "current": 1,
    "pages": 10
  }
}
```

### 游标分页

适用于 H5 移动端列表（无限滚动）：

**请求参数**：
```
size=10&cursorId=12345
```

**响应格式**（`CursorPageResult`）：
```json
{
  "code": 200,
  "data": {
    "list": [...],
    "cursorId": "12340",
    "hasMore": true
  }
}
```

首次请求不传 `cursorId`，后续请求传上一页返回的 `cursorId`。

## RESTful 设计规范

### URL 规则

- 使用小写字母和连字符
- 资源名使用名词
- 集合操作使用复数

### HTTP 方法

| 操作 | 方法 | 示例 |
|------|------|------|
| 查询列表 | GET | `GET /house/page` |
| 查询详情 | GET | `GET /house/{id}` |
| 创建 | POST | `POST /agreement/create` |
| 更新 | PUT | `PUT /house/landlord/{id}` |
| 部分更新 | PATCH | `PATCH /ai/session/title` |
| 删除 | DELETE | `DELETE /favorites/{houseId}` |

### 角色权限路由

| 路径前缀 | 角色 | 说明 |
|----------|------|------|
| `/admin/*` | ADMIN | 管理端专属接口 |
| `/house/landlord/*` | LANDLORD | 房东端房源管理 |
| `/auth/*`, `/house/page` | 公开 | 无需登录 |
| 其他 | 登录用户 | 需要有效 Token |

## API 文档

系统使用 Knife4j 4.5.0（基于 OpenAPI 3）自动生成 API 文档。

**访问地址**：`http://localhost:8080/doc.html`

文档包含：
- 所有 Controller 的接口定义
- 请求/响应参数的完整类型描述
- 在线调试功能
- Token 认证配置（SecurityScheme = Bearer）

### 注解使用

```java
@Tag(name = "房源管理", description = "房源 CRUD 操作")
@RestController
@RequestMapping("/house")
public class HouseController {

    @Operation(summary = "房源详情", description = "根据 ID 获取房源详细信息")
    @GetMapping("/{id}")
    public Result<HouseDetailVO> getDetail(@PathVariable Long id) { ... }
}
```

## 数据校验

使用 JSR 380（Bean Validation）进行参数校验：

```java
public class LoginDTO {
    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度 6-20 位")
    private String password;
}
```

校验失败统一返回 400 错误码及具体字段错误信息。

支持分组校验：`CreateGroup` / `UpdateGroup`，区分创建和更新场景的不同校验规则。
