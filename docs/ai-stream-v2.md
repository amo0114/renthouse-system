# AI 流式协议 v2（Markdown + 结构化 Part）

## 目标

- 保留现有 `/ai/stream` 文本流接口
- 新增 `/ai/stream/v2` 事件流协议，支持：
  - Markdown 文本流式输出
  - 结构化消息分块（卡片、按钮、引用）
  - 前端按 `partType` 组件化渲染

## SSE 事件格式

每条 `data:` 为 JSON：

```json
{
  "version": "2",
  "event": "part.delta",
  "messageId": "m_1740000000000",
  "partId": "p_1",
  "role": "assistant",
  "partType": "markdown_text",
  "seq": 3,
  "payload": { "text": "你好，" },
  "ts": 1740000000123
}
```

## 事件序列

1. `message.start`
2. `part.start`
3. `part.delta`（可多次）
4. `part.done`
5. `message.done`
6. `done`

## 已约定的 `partType`

- `markdown_text`
- `house_card`
- `action_buttons`
- `citation_list`
- `error_notice`

## 前端渲染约束

- 文本 part 使用合帧渲染（约 33ms 一次），避免每 token 全量 Markdown parse。
- 所有消息统一为 `message.parts` 模型，按 `partType` 动态组件渲染。

## 部署侧要求

- Nginx 针对 `/api/ai/stream/v2` 必须关闭代理缓冲：
  - `proxy_buffering off`
  - `add_header X-Accel-Buffering no`
