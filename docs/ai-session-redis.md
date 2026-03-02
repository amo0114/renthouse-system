# AI 会话历史（Redis 版，最小可落地）

## 目标

- 不新增数据库表
- 先实现 AI 会话列表、历史消息查看、会话标题修改、会话删除
- 与现有 `RedisChatMemory` 保持兼容

## Redis Key 设计

- 会话记忆：
  - `rent:ai:chat:memory:{userId}:{sessionId}`
  - 类型：List（JSON 消息）
- 会话元信息：
  - `rent:ai:chat:session:{userId}:{sessionId}`
  - 类型：Hash（title/createdAt/lastActiveAt/lastPreview/msgCount/deleted）
- 会话索引：
  - `rent:ai:chat:sessions:{userId}`
  - 类型：ZSet（member=sessionId, score=lastActiveAt）

## 接口

- `POST /ai/session/create`
- `GET /ai/session/list?page=1&size=10`
- `GET /ai/session/messages?sessionId=xxx&page=1&size=20`
- `PATCH /ai/session/title`
- `DELETE /ai/session/{sessionId}`

## 行为说明

- 每次 `/ai/chat`、`/ai/stream`、`/ai/stream/v2` 成功完成后会自动 `touchSession`：
  - 刷新会话活跃时间
  - 更新预览文案
  - 同步消息条数（基于 memory list）
  - 更新 ZSet 索引顺序
- 会话列表查询会在索引为空时尝试从 `memory:{userId}:*` 自动回填 session 索引与元信息（兼容旧数据）。
- 前端历史回填采用分页拉取（默认最多 10 页 × 100 条），避免仅取 100 条导致“查不到更早消息”。

## TTL 建议

- `memory`: 7 天
- `session meta/index`: 30 天
