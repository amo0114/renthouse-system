# 系统配置中心接口契约文档

## 1. 文档说明

本文档定义配置中心管理端接口契约，适用于后端 `backend` 模块后续新增的 `/admin/config/*` 接口。

本文档接口风格基于当前项目既有约定整理，主要参考以下实现风格：

- 统一响应包装：`backend/src/main/java/com/snowvictor/renthousebackend/common/result/Result.java`
- 分页查询基类：`backend/src/main/java/com/snowvictor/renthousebackend/common/entity/PageQuery.java`
- 管理端控制器风格：`backend/src/main/java/com/snowvictor/renthousebackend/modules/admin/controller/AdminAgreementController.java`
- 管理端控制器风格：`backend/src/main/java/com/snowvictor/renthousebackend/modules/admin/controller/AdminHouseController.java`

说明：

- 当前仓库尚未存在正式的配置中心控制器与 DTO/VO。
- 本文档是在现有项目约定基础上的“待实现接口契约”，用于指导后续开发、前后端联调与测试。

## 2. 通用约定

### 2.1 路径前缀

- 管理端统一前缀：`/admin/config`

### 2.2 鉴权规则

- 管理端接口默认要求 `ADMIN` 角色。
- 细粒度权限建议采用：
  - `SYS_CONFIG_READ`
  - `SYS_CONFIG_EDIT`
  - `SYS_CONFIG_RELEASE`
  - `SYS_CONFIG_ROLLBACK`

### 2.3 响应结构

所有接口统一返回：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {},
  "timestamp": 1706234567890
}
```

字段说明：

| 字段 | 类型 | 说明 |
|------|------|------|
| `code` | `number` | 业务状态码，成功为 `200` |
| `message` | `string` | 业务提示语 |
| `data` | `object|null` | 返回数据 |
| `timestamp` | `number` | 服务端响应时间戳 |

### 2.4 分页约定

分页查询沿用项目现有 `PageQuery` 约定：

| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| `pageNo` | `number` | 否 | `1` | 页码，从 1 开始 |
| `pageSize` | `number` | 否 | `10` | 每页条数，最大 `100` |

分页返回建议沿用 MyBatis-Plus `IPage` 序列化结构：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "records": [],
    "total": 0,
    "size": 10,
    "current": 1,
    "pages": 0
  },
  "timestamp": 1706234567890
}
```

### 2.5 secret 字段约定

- secret 类型配置值不得明文回显。
- 列表、详情接口中，secret 值统一返回掩码：`******`
- 编辑 secret 时：
  - 前端传空字符串或不传：表示“不修改”
  - 前端传非空值：表示“更新为新值”

### 2.6 并发控制约定

- 更新类接口必须传 `version`
- 若版本不一致，返回 `CONFIG_VERSION_CONFLICT`

## 3. 数据对象约定

## 3.1 ConfigPageQueryDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `pageNo` | `number` | 否 | 页码 |
| `pageSize` | `number` | 否 | 每页条数 |
| `env` | `string` | 否 | 环境，如 `dev/test/prod` |
| `groupCode` | `string` | 否 | 配置分组 |
| `keyword` | `string` | 否 | 搜索 `configKey` 或备注 |
| `isEnabled` | `boolean` | 否 | 是否启用 |
| `isSecret` | `boolean` | 否 | 是否敏感 |

## 3.2 ConfigSaveDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `configKey` | `string` | 是 | 配置键，按命名规范填写 |
| `configValue` | `string` | 是 | 配置值；secret 新增时必填 |
| `valueType` | `string` | 是 | `STRING/NUMBER/BOOLEAN/JSON` |
| `groupCode` | `string` | 是 | 配置分组 |
| `env` | `string` | 是 | 环境 |
| `isSecret` | `boolean` | 是 | 是否敏感 |
| `isEnabled` | `boolean` | 否 | 是否启用，默认 `true` |
| `effectiveMode` | `string` | 是 | `NEXT_REQUEST/RESTART_REQUIRED` |
| `remark` | `string` | 否 | 备注 |

## 3.3 ConfigUpdateDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `configValue` | `string` | 否 | 新配置值；secret 空值表示不修改 |
| `valueType` | `string` | 是 | `STRING/NUMBER/BOOLEAN/JSON` |
| `groupCode` | `string` | 是 | 配置分组 |
| `isEnabled` | `boolean` | 是 | 是否启用 |
| `effectiveMode` | `string` | 是 | 生效方式 |
| `remark` | `string` | 否 | 备注 |
| `version` | `number` | 是 | 乐观锁版本 |

## 3.4 ConfigEnableDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `isEnabled` | `boolean` | 是 | 启停状态 |
| `version` | `number` | 是 | 当前版本 |

## 3.5 ConfigDetailVO

建议字段：

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | `number` | 主键 |
| `configKey` | `string` | 配置键 |
| `configValueMasked` | `string` | 明文配置返回值；secret 返回 `******` |
| `valueType` | `string` | 值类型 |
| `groupCode` | `string` | 分组 |
| `env` | `string` | 环境 |
| `isSecret` | `boolean` | 是否敏感 |
| `isEnabled` | `boolean` | 是否启用 |
| `effectiveMode` | `string` | 生效方式 |
| `remark` | `string` | 备注 |
| `version` | `number` | 当前版本 |
| `updatedBy` | `number` | 更新人 |
| `updatedTime` | `string` | 更新时间 |

## 3.6 ReleaseCreateDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `env` | `string` | 是 | 目标环境 |
| `remark` | `string` | 否 | 发布说明 |
| `configKeys` | `array<string>` | 否 | 指定发布的 key；为空表示发布当前环境全部草稿 |

## 3.7 RollbackDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `releaseNo` | `string` | 是 | 回滚目标发布单号 |
| `remark` | `string` | 否 | 回滚说明 |

## 3.8 ConnectionTestDTO

建议字段：

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `groupCode` | `string` | 是 | 目标分组，如 `AMAP/LLM/OSS` |
| `env` | `string` | 是 | 环境 |
| `overrideValues` | `object` | 否 | 用于测试连接的临时覆盖值，不落库 |

## 4. 接口清单

## 4.1 配置分页查询

### 接口

`GET /admin/config/page`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_READ`

### Query 参数

见 `ConfigPageQueryDTO`

### 成功响应示例

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "records": [
      {
        "id": 1,
        "configKey": "amap.api.key",
        "configValueMasked": "******",
        "valueType": "STRING",
        "groupCode": "AMAP",
        "env": "dev",
        "isSecret": true,
        "isEnabled": true,
        "effectiveMode": "NEXT_REQUEST",
        "remark": "高德地图 Web Key",
        "version": 3,
        "updatedBy": 1,
        "updatedTime": "2026-03-18 16:00:00"
      }
    ],
    "total": 1,
    "size": 10,
    "current": 1,
    "pages": 1
  },
  "timestamp": 1706234567890
}
```

## 4.2 配置详情

### 接口

`GET /admin/config/{id}`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_READ`

### Path 参数

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `id` | `number` | 是 | 配置主键 |

### 成功响应

- 返回 `ConfigDetailVO`
- secret 字段只返回掩码，不返回明文

## 4.3 新增配置

### 接口

`POST /admin/config`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_EDIT`

### 请求体

见 `ConfigSaveDTO`

### 请求示例

```json
{
  "configKey": "amap.api.key",
  "configValue": "your-key",
  "valueType": "STRING",
  "groupCode": "AMAP",
  "env": "dev",
  "isSecret": true,
  "isEnabled": true,
  "effectiveMode": "NEXT_REQUEST",
  "remark": "高德地图 Web Key"
}
```

### 成功响应示例

```json
{
  "code": 200,
  "message": "操作成功",
  "data": null,
  "timestamp": 1706234567890
}
```

## 4.4 更新配置

### 接口

`PUT /admin/config/{id}`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_EDIT`

### 请求体

见 `ConfigUpdateDTO`

### 更新规则

- 非 secret 字段：`configValue` 必填
- secret 字段：
  - `configValue` 空字符串或不传：不修改密文
  - `configValue` 非空：更新密文

## 4.5 启停配置

### 接口

`PATCH /admin/config/{id}/enable`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_EDIT`

### 请求体示例

```json
{
  "isEnabled": false,
  "version": 3
}
```

## 4.6 测试连接

### 接口

`POST /admin/config/test-connection`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_EDIT`
- 生产环境建议要求 `SYS_CONFIG_RELEASE`

### 请求体

见 `ConnectionTestDTO`

### 说明

- 该接口仅校验外部依赖联通性，不落库。
- 支持对 `AMAP`、`LLM`、`OSS` 三类配置进行测试。

### 成功响应示例

```json
{
  "code": 200,
  "message": "连接测试成功",
  "data": {
    "success": true,
    "message": "连接测试成功"
  },
  "timestamp": 1706234567890
}
```

## 4.7 创建发布单

### 接口

`POST /admin/config/release`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_RELEASE`

### 请求体

见 `ReleaseCreateDTO`

### 成功响应示例

```json
{
  "code": 200,
  "message": "发布成功",
  "data": {
    "releaseNo": "CFG-20260318-0001"
  },
  "timestamp": 1706234567890
}
```

## 4.8 发布记录分页

### 接口

`GET /admin/config/release/page`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_READ`

### Query 参数

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `pageNo` | `number` | 否 | 页码 |
| `pageSize` | `number` | 否 | 每页条数 |
| `env` | `string` | 否 | 环境 |
| `releaseNo` | `string` | 否 | 发布单号 |

## 4.9 发布详情

### 接口

`GET /admin/config/release/{releaseNo}`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_READ`

### 返回内容

- 发布基础信息
- 发布人
- 发布时间
- 变更明细
- 每项配置的 `oldValueHash/newValueHash`

## 4.10 回滚

### 接口

`POST /admin/config/rollback`

### 权限

- `ADMIN`
- 建议附加：`SYS_CONFIG_ROLLBACK`

### 请求体

见 `RollbackDTO`

### 规则

- 回滚以 `releaseNo` 为单位执行
- 回滚后必须生成新的回滚记录，不覆盖原发布记录

## 5. 状态与枚举约定

### 5.1 valueType

| 值 | 说明 |
|----|------|
| `STRING` | 普通字符串 |
| `NUMBER` | 数字 |
| `BOOLEAN` | 布尔值 |
| `JSON` | JSON 对象或数组 |

### 5.2 effectiveMode

| 值 | 说明 |
|----|------|
| `NEXT_REQUEST` | 缓存失效后下次调用生效 |
| `RESTART_REQUIRED` | 需要重启应用后生效 |

### 5.3 groupCode

建议初始分组：

| 值 | 说明 |
|----|------|
| `AMAP` | 高德地图 |
| `LLM` | 大模型 |
| `OSS` | 文件存储 |
| `BIZ` | 业务参数 |
| `SCHEDULE` | 调度任务相关参数 |

## 6. 校验规则

- `configKey`：必填，最长 128，必须满足小写点分命名规范
- `env`：必填，建议仅允许 `dev/test/prod`
- `groupCode`：必填，最长 32
- `valueType`：必填，枚举值校验
- `effectiveMode`：必填，枚举值校验
- `configValue`：
  - `JSON` 类型必须可被解析
  - `BOOLEAN` 类型仅允许 `true/false`
  - secret 新增时不能为空

## 7. 错误码建议

| 错误码 | 场景 | 说明 |
|--------|------|------|
| `CONFIG_NOT_FOUND` | 查询/更新/启停/回滚 | 配置不存在 |
| `CONFIG_KEY_DUPLICATE` | 新增 | 同环境下 key 冲突 |
| `CONFIG_VERSION_CONFLICT` | 更新/启停 | 并发修改冲突 |
| `CONFIG_VALUE_INVALID` | 新增/更新 | 配置值格式错误 |
| `CONFIG_DECRYPT_FAILED` | 读取/发布/回滚 | 密文解密失败 |
| `CONFIG_RELEASE_FAILED` | 发布 | 发布流程异常 |
| `CONFIG_ROLLBACK_FAILED` | 回滚 | 回滚流程异常 |
| `CONFIG_CONNECTION_TEST_FAILED` | 测试连接 | 外部依赖校验失败 |

## 8. 审计要求

所有写操作接口必须接入操作日志，至少记录：

- 操作类型
- 配置 key
- env
- 操作人
- 请求 IP
- 版本号
- 关联发布单号
- 结果状态

禁止记录：

- 明文 secret
- 测试连接时提交的原始密钥

## 9. 版本管理要求

- 本文档一旦与代码实现不一致，以代码评审后的最新契约修订版为准。
- 接口字段变更、路径变更、错误码变更，必须同步更新本文档。
