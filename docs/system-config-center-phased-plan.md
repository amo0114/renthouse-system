# 系统配置中心分阶段落地计划（Spring Boot + Vue3 Admin）

## 1. 结论与总体评估
你的方案整体可行，且技术路线正确：
- 架构上采用 **DB 配置中心 + 加密存储 + 缓存 + 审计 + 发布/回滚**，适配当前单体 Spring Boot 项目。
- 能覆盖你关心的配置域：`AMAP`、`LLM(OpenAI/Gemini/兼容)`、`OSS(Aliyun/MinIO)`、业务配置。
- 在不引入过高复杂度的前提下，具备后续扩展到多实例、灰度发布、配置回滚的能力。

推荐执行顺序：先做 **MVP（可安全读写 + 缓存生效）**，再做 **发布与回滚**，最后做 **多实例一致性与灰度**。

---

## 2. 目标与范围
## 2.1 目标
- 在 Admin 端提供可维护的系统配置页面。
- 敏感信息（Key/Secret）不明文存储、不明文回显、不明文日志。
- 配置更新后可快速生效（至少“下次调用即生效”）。
- 支持按环境（DEV/TEST/PROD）隔离配置。

## 2.2 范围（本计划）
- 后端：配置数据模型、服务层、缓存、加解密、权限与审计、发布回滚。
- 前端 Admin：配置列表、编辑、发布管理（分阶段逐步开放）。
- 配置接入：优先改造 `AMAP`、`LLM`、`OSS` 三类读取链路。

---

## 3. 分阶段计划
## Phase 0：设计冻结与准备（0.5 天）
### 目标
- 冻结数据模型、密钥管理方式、权限命名规范。

### 任务
- 确认表结构与索引。
- 确认加密方案（推荐 `AES-GCM` 或 `Jasypt`）。
- 确认主密钥注入方式（环境变量或容器 Secret）。
- 确认权限点：`SYS_CONFIG_READ`、`SYS_CONFIG_EDIT`、`SYS_CONFIG_RELEASE`。

### 产出
- 设计评审记录（简版）。
- SQL 初稿与接口草案。

### 验收
- 架构、字段、权限、加密方案全部确认，无待定项。

---

## Phase 1：MVP（配置可管可用，安全落地）（2~3 天）
### 目标
- 实现“可维护 + 可读取 + 可生效”的最小闭环。

### 后端任务
1. 建表：`sys_config`
- 关键字段：`config_key`、`config_value_enc`、`value_type`、`group_code`、`env`、`is_secret`、`is_enabled`、`version`、审计字段。
- 索引：`uniq(env, config_key)`。

2. 服务层
- `ConfigService`：按 `env + key` 获取配置；支持分组查询。
- `ConfigCryptoService`：敏感值加解密。
- `ConfigCacheService`：Redis 缓存读写与失效。

3. 管理接口
- 配置分页/查询、新增、编辑、启停。
- secret 字段返回掩码，不返回明文。
- 编辑 secret 时：空值=不变，非空=更新密文。

4. 权限与审计
- 接入管理端角色权限校验。
- 记录操作日志（不写明文值）。

### 前端 Admin 任务
- 页面：配置列表 + 编辑弹窗（按组筛选、按 env 切换、key 搜索）。
- secret 项展示 `******`，编辑留空表示不修改。
- JSON 值编辑时做格式校验。

### 配置接入任务
- 将 `AMAP` 读取切换为优先读取配置中心（无值回退到 `application.yml`）。
- 同步接入 `LLM`、`OSS` 基础字段读取。

### 验收标准
- Admin 可增改查停用配置。
- 敏感项不明文回显。
- 更新后缓存失效并在后续请求生效。
- 关键路径（AMAP/LLM/OSS）能从配置中心读取。

---

## Phase 2：发布与回滚（P1）（2 天）
### 目标
- 将“直接修改即生效”升级为“草稿 -> 发布 -> 可回滚”。

### 后端任务
1. 新增表
- `sys_config_release`
- `sys_config_release_item`

2. 发布流程
- 草稿变更汇总 -> 一键发布 -> 生成 `release_no` 快照。
- 发布后统一清缓存（或版本化缓存 key）。

3. 回滚流程
- 选择历史 `release_no` 一键回滚。
- 回滚同样触发缓存失效。

### 前端 Admin 任务
- 发布管理页面：草稿差异、发布按钮、发布记录列表、回滚按钮。

### 验收标准
- 可查看发布历史。
- 可回滚到指定版本并生效。
- 回滚过程敏感值仍不明文暴露。

---

## Phase 3：可观测与一致性增强（P2）（1~2 天）
### 目标
- 提升多实例一致性、运维可观测、变更可追踪。

### 任务
- 变更事件：Redis Pub/Sub 或 MQ 广播清本地缓存。
- 监控指标：配置读取命中率、发布成功率、回滚次数、失败原因。
- 审计增强：记录 `old/new` 的 hash 与 release 关联。

### 验收标准
- 多实例变更后短时间内一致生效。
- 可追踪“谁在何时改了什么（不含明文）”。

---

## 4. 关键设计约束
## 4.1 安全红线
- secret 不明文存库、不明文回显、不明文日志。
- 主密钥不得入库、不得进 Git，必须环境注入。
- 普通业务接口不可暴露配置枚举能力。

## 4.2 兼容策略
- 配置读取顺序建议：
1. 配置中心（缓存）
2. 本地 yml 回退（防止配置中心缺项导致服务不可用）

## 4.3 变更策略
- MVP 阶段允许“保存即生效”。
- 上线后尽快启用“发布模式”，降低误操作风险。

---

## 5. 数据模型建议（MVP）
## 5.1 `sys_config`
- `id` bigint pk
- `config_key` varchar(128) not null
- `config_value_enc` text not null
- `value_type` varchar(16) not null
- `group_code` varchar(32) not null
- `env` varchar(16) not null
- `is_secret` tinyint not null default 0
- `is_enabled` tinyint not null default 1
- `remark` varchar(255) null
- `version` int not null default 0
- `updated_by` bigint null
- `updated_time` datetime null
- unique index `uk_env_key(env, config_key)`

---

## 6. 初始配置键清单（建议）
## 6.1 AMAP
- `amap.web.key`
- `amap.web.private_key`
- `amap.timeout_ms`

## 6.2 LLM
- `llm.provider`
- `llm.base_url`
- `llm.api_key`
- `llm.model_default`
- `llm.timeout_ms`

## 6.3 OSS / MinIO
- `oss.provider` (`aliyun|minio`)
- `oss.endpoint`
- `oss.bucket`
- `oss.access_key_id`
- `oss.access_key_secret`
- `oss.region`（可选）

---

## 7. 风险与应对
- 风险：误改 secret 导致外部服务不可用  
应对：发布前“测试连接”与回滚机制。

- 风险：缓存未及时失效造成配置不一致  
应对：更新后主动清缓存 + 兜底 TTL。

- 风险：主密钥管理不规范  
应对：仅环境注入，轮换流程文档化。

---

## 8. 里程碑与排期建议
- M1（Phase 0 + Phase 1）：3 天
- M2（Phase 2）：2 天
- M3（Phase 3）：1~2 天

总计：6~7 天（单人开发，含联调与回归）

---

## 9. 实施顺序建议（落地优先级）
1. 先做 MVP（可读可写可生效、安全过关）。
2. 立即接 AMAP（你当前最依赖），再接 LLM、OSS。
3. 再上线发布回滚与测试连接。
4. 最后做多实例一致性与监控。

