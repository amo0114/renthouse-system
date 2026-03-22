# 系统配置中心配置键清单

## 1. 文档说明

本文档从当前项目实际配置出发，整理适合纳入配置中心管理的配置键，并标注其当前来源、类型、敏感级别、默认值与生效方式。

本清单的数据来源于当前仓库中的真实文件，包括但不限于：

- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/application-dev.yml`
- `backend/src/main/resources/application-docker.yml`
- `backend/src/main/resources/application-test.yml`
- `.env.example`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/AmapProperties.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/FileDomainProperties.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/XxlJobConfig.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/RedissonConfig.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/map/service/impl/MapServiceImpl.java`

说明：

- 本文档不重复暴露仓库中的真实敏感值。
- 对敏感项默认使用“环境变量”或“密文存储”描述，不在文档中回填明文。
- 本文档同时区分“建议纳入配置中心”和“不建议纳入配置中心”的配置。

## 2. 字段说明

| 字段 | 说明 |
|------|------|
| `当前配置键` | 当前项目中已经存在的真实配置路径 |
| `建议配置中心键` | 建议迁移到配置中心后的统一键名 |
| `类型` | `STRING/NUMBER/BOOLEAN/JSON` |
| `敏感` | 是否应按 secret 管理 |
| `默认值` | 代码或配置中的默认值；敏感项不回填明文 |
| `生效方式` | `NEXT_REQUEST/RESTART_REQUIRED` |
| `来源` | 当前配置来源文件或读取类 |
| `说明` | 业务用途与迁移建议 |

## 3. 建议纳入配置中心

### 3.1 AMAP 高德地图

| 当前配置键 | 建议配置中心键 | 类型 | 敏感 | 默认值 | 生效方式 | 来源 | 说明 |
|------|------|------|------|------|------|------|------|
| `amap.api.key` | `amap.api.key` | STRING | 是 | 环境变量 `AMAP_API_KEY` | NEXT_REQUEST | `application.yml` + `AmapProperties` + `MapServiceImpl` | 高德 Web Key，地图接口调用必需 |
| `amap.api.private-key` | `amap.api.private_key` | STRING | 是 | 环境变量 `AMAP_API_PRIVATE_KEY` | NEXT_REQUEST | `application.yml` + `AmapProperties` | 高德签名私钥，可选 |
| `amap.api.geocoding-url` | `amap.api.geocoding_url` | STRING | 否 | `https://restapi.amap.com/v3/geocode/geo` | NEXT_REQUEST | `application.yml` + `AmapProperties` | 当前仅在属性类中定义，后续可统一成可配置外部地址 |
| `amap.api.timeout` | `amap.timeout_ms` | NUMBER | 否 | `5000` | NEXT_REQUEST | `application.yml` + `AmapProperties` + `MapServiceImpl` | HTTP 请求超时 |
| `amap.api.retry-times` | `amap.retry_times` | NUMBER | 否 | `2` | NEXT_REQUEST | `application.yml` + `AmapProperties` + `MapServiceImpl` | 高德调用重试次数 |

### 3.2 LLM / Spring AI / SiliconFlow

| 当前配置键 | 建议配置中心键 | 类型 | 敏感 | 默认值 | 生效方式 | 来源 | 说明 |
|------|------|------|------|------|------|------|------|
| `spring.ai.openai.base-url` | `llm.base_url` | STRING | 否 | `https://api.siliconflow.cn` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | 当前通过 Spring AI 自动装配读取 |
| `spring.ai.openai.api-key` | `llm.api_key` | STRING | 是 | 环境变量 `SILICONFLOW_API_KEY` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | LLM API Key |
| `spring.ai.openai.chat.options.model` | `llm.model_default` | STRING | 否 | `deepseek-ai/DeepSeek-V3.2` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | 默认模型 |
| `ai.provider` | `llm.provider` | STRING | 否 | `siliconflow` | NEXT_REQUEST | `application.yml` | 当前仅在配置文件中声明，代码中未发现直接读取，建议后续统一收口 |

### 3.3 文件存储与文件域名

| 当前配置键 | 建议配置中心键 | 类型 | 敏感 | 默认值 | 生效方式 | 来源 | 说明 |
|------|------|------|------|------|------|------|------|
| `dromara.x-file-storage.default-platform` | `oss.default_platform` | STRING | 否 | `minio-1` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | 默认存储平台 |
| `dromara.x-file-storage.thumbnail-suffix` | `oss.thumbnail_suffix` | STRING | 否 | `.min.jpg` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | 缩略图后缀 |
| `dromara.x-file-storage.minio[0].access-key` | `oss.access_key_id` | STRING | 是 | 环境变量或本地开发值 | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | MinIO Access Key |
| `dromara.x-file-storage.minio[0].secret-key` | `oss.access_key_secret` | STRING | 是 | 环境变量或本地开发值 | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | MinIO Secret Key |
| `dromara.x-file-storage.minio[0].end-point` | `oss.endpoint` | STRING | 否 | 开发环境主机或 `http://minio:9000` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | MinIO Endpoint |
| `dromara.x-file-storage.minio[0].bucket-name` | `oss.bucket` | STRING | 否 | `rent-house` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | MinIO Bucket |
| `dromara.x-file-storage.minio[0].domain` | `oss.domain` | STRING | 否 | 空 | RESTART_REQUIRED | `application-docker.yml` | x-file-storage 域名配置 |
| `dromara.x-file-storage.minio[0].base-path` | `oss.base_path` | STRING | 否 | `upload/` | RESTART_REQUIRED | `application-dev.yml` / `application-docker.yml` | 上传基础路径 |
| `file.domain.minio` | `file.domain.minio` | STRING | 否 | 开发环境 URL 或环境变量回退 | NEXT_REQUEST | `FileDomainProperties` + yml | 文件访问域名 |
| `file.domain.oss` | `file.domain.oss` | STRING | 否 | 空 | NEXT_REQUEST | `FileDomainProperties` | 预留阿里云 OSS 域名 |
| `file.domain.cos` | `file.domain.cos` | STRING | 否 | 空 | NEXT_REQUEST | `FileDomainProperties` | 预留腾讯云 COS 域名 |
| `file.domain.local` | `file.domain.local` | STRING | 否 | 空 | NEXT_REQUEST | `FileDomainProperties` | 预留本地域名 |
| `file.domain.cdn` | `file.domain.cdn` | STRING | 否 | 空 | NEXT_REQUEST | `FileDomainProperties` | 预留 CDN 域名 |
| `file.domain.custom` | `file.domain.custom` | JSON | 否 | `{}` | NEXT_REQUEST | `FileDomainProperties` | 自定义平台到域名映射 |

### 3.4 XXL-JOB 调度配置

| 当前配置键 | 建议配置中心键 | 类型 | 敏感 | 默认值 | 生效方式 | 来源 | 说明 |
|------|------|------|------|------|------|------|------|
| `xxl.job.admin.addresses` | `schedule.xxl.admin_addresses` | STRING | 否 | Docker 默认值或开发环境地址 | RESTART_REQUIRED | `XxlJobConfig` + yml | 调度中心地址 |
| `xxl.job.accessToken` | `schedule.xxl.access_token` | STRING | 是 | `default_token` | RESTART_REQUIRED | `XxlJobConfig` + yml | XXL-JOB 通讯令牌 |
| `xxl.job.executor.appname` | `schedule.xxl.executor_appname` | STRING | 否 | `rent-house-backend` | RESTART_REQUIRED | `XxlJobConfig` + yml | 执行器名称 |
| `xxl.job.executor.address` | `schedule.xxl.executor_address` | STRING | 否 | 空 | RESTART_REQUIRED | `XxlJobConfig` + yml | 执行器注册地址 |
| `xxl.job.executor.ip` | `schedule.xxl.executor_ip` | STRING | 否 | 空 | RESTART_REQUIRED | `XxlJobConfig` + yml | 执行器 IP |
| `xxl.job.executor.port` | `schedule.xxl.executor_port` | NUMBER | 否 | `9999` | RESTART_REQUIRED | `XxlJobConfig` + yml | 执行器端口 |
| `xxl.job.executor.logpath` | `schedule.xxl.log_path` | STRING | 否 | `/data/applogs/xxl-job/jobhandler` | RESTART_REQUIRED | `XxlJobConfig` + yml | 日志路径 |
| `xxl.job.executor.logretentiondays` | `schedule.xxl.log_retention_days` | NUMBER | 否 | `30` | RESTART_REQUIRED | `XxlJobConfig` + yml | 日志保留天数 |

### 3.5 可选业务与运行时参数

这类配置当前尚未以正式 key 形式存在于项目中，但从现有业务实现可看出后续有必要纳入配置中心：

| 当前状态 | 建议配置中心键 | 类型 | 敏感 | 默认值 | 生效方式 | 来源 | 说明 |
|------|------|------|------|------|------|------|------|
| 代码中存在硬编码 | `home.stats.good_rate_text` | STRING | 否 | `98%` | NEXT_REQUEST | `HomeStatsServiceImpl` | 当前首页好评率写死，建议配置化 |
| 代码中存在硬编码 | `dashboard.monthly_income_mock` | NUMBER | 否 | `100000` | NEXT_REQUEST | `DashboardServiceImpl` | 当前后台月收入写死，建议后续清理或仅开发环境保留 |

## 4. 暂不建议纳入配置中心

以下配置虽然存在于项目中，但更适合继续由本地配置文件、环境变量或容器编排管理，不建议在配置中心第一阶段纳入。

### 4.1 基础设施连接类

| 当前配置键 | 类型 | 敏感 | 当前默认值 | 来源 | 不建议纳入原因 |
|------|------|------|------|------|------|
| `spring.datasource.url` | STRING | 否 | 各环境不同 | `application-dev.yml` / `application-docker.yml` | 数据源初始化发生在启动期，属基础设施配置 |
| `spring.datasource.username` | STRING | 是 | 各环境不同 | 同上 | 启动期绑定，修改需重启 |
| `spring.datasource.password` | STRING | 是 | 环境变量或本地开发值 | 同上 | 高敏感，且为基础设施连接配置 |
| `spring.data.redis.host` | STRING | 否 | `redis` 或开发环境地址 | yml + `RedissonConfig` | Redis 客户端初始化依赖，修改需重启 |
| `spring.data.redis.port` | NUMBER | 否 | `6379` | yml + `RedissonConfig` | 同上 |
| `spring.data.redis.password` | STRING | 是 | 空或环境变量 | yml + `RedissonConfig` | 同上 |
| `spring.data.redis.database` | NUMBER | 否 | `0/1` | yml + `RedissonConfig` | 同上 |
| `spring.rabbitmq.host` | STRING | 否 | `rabbitmq` 或开发环境地址 | yml | RabbitMQ 自动装配启动期读取 |
| `spring.rabbitmq.port` | NUMBER | 否 | `5672` | yml | 启动期基础设施配置 |
| `spring.rabbitmq.username` | STRING | 是 | `guest` 或开发环境值 | yml | 高敏感连接账户 |
| `spring.rabbitmq.password` | STRING | 是 | 环境变量或本地开发值 | yml | 高敏感连接密码 |
| `spring.rabbitmq.virtual-host` | STRING | 否 | `/` 或 `/renthouse` | yml | 启动期连接配置 |

### 4.2 认证与框架行为类

| 当前配置键 | 类型 | 敏感 | 当前默认值 | 来源 | 不建议纳入原因 |
|------|------|------|------|------|------|
| `sa-token.token-name` | STRING | 否 | `Authorization` | `application.yml` / `application-dev.yml` / `application-docker.yml` | 属认证框架基础行为配置 |
| `sa-token.timeout` | NUMBER | 否 | `604800` | 同上 | 修改涉及鉴权策略调整，适合发布式配置，不建议首期动态化 |
| `sa-token.active-timeout` | NUMBER | 否 | `-1` | 同上 | 同上 |
| `sa-token.is-concurrent` | BOOLEAN | 否 | `true` | 同上 | 同上 |
| `sa-token.is-share` | BOOLEAN | 否 | `false` | 同上 | 同上 |
| `sa-token.token-prefix` | STRING | 否 | `Bearer` | 同上 | 同上 |
| `sa-token.is-log` | BOOLEAN | 否 | `false` | 同上 | 同上 |
| `sa-token.max-login-count` | NUMBER | 否 | `3` | 同上 | 可后续评估是否转入配置中心，首期不建议 |
| `sa-token.is-read-body` | BOOLEAN | 否 | `false` | `application.yml` | 基础鉴权行为 |
| `sa-token.is-read-header` | BOOLEAN | 否 | `true` | `application.yml` | 基础鉴权行为 |
| `sa-token.is-read-cookie` | BOOLEAN | 否 | `false` | `application.yml` | 基础鉴权行为 |

### 4.3 文档、监控与开发辅助

| 当前配置键 | 类型 | 敏感 | 当前默认值 | 来源 | 不建议纳入原因 |
|------|------|------|------|------|------|
| `knife4j.enable` | BOOLEAN | 否 | `true` | `application-dev.yml` / `application-docker.yml` | 更适合作为环境控制项 |
| `knife4j.setting.language` | STRING | 否 | `zh_CN` | 同上 | 低价值动态化 |
| `management.endpoints.web.exposure.include` | STRING | 否 | `health` | `application-docker.yml` | 运维与暴露面配置，建议环境级管理 |
| `logging.level.org.springframework.ai.chat.client.advisor` | STRING | 否 | `DEBUG` | `application.yml` | 日志级别建议继续由环境配置管理 |

## 5. 当前项目中的额外配置观察

### 5.1 需要注意的项目现状

- `application.yml` 中存在 `amap.api.*` 与 `ai.provider`。
- `application-dev.yml`、`application-docker.yml` 中存在 `spring.ai.openai.*`，说明当前 AI 真实接入点是 Spring AI 自动装配，而不是自定义配置类。
- `application-docker.yml` 中 `ai.openai` 当前缩进位于 `management` 节点下方，后续落配置中心时应同步修正为标准 `spring.ai.openai.*` 层级。
- `application-test.yml` 中存在 `jwt.*`，但主业务代码中当前未检索到对应读取链路，暂不纳入配置中心清单。

### 5.2 迁移优先级建议

建议优先迁移：

1. `AMAP`
2. `LLM`
3. `OSS / file.domain`
4. `XXL-JOB`

不建议第一阶段迁移：

1. `spring.datasource.*`
2. `spring.data.redis.*`
3. `spring.rabbitmq.*`
4. `sa-token.*`
5. `knife4j.*`
6. `management.*`

## 6. 落地要求

- 配置中心中的 key 命名应优先兼容当前项目现有配置语义。
- 新旧配置切换时，必须保留本地 yml 回退能力。
- secret 类型配置必须通过密文存储和掩码展示实现。
- 新增配置键、删除配置键、调整默认值时，必须同步更新本文档。
