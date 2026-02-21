# 聊天 WebSocket 实现说明

## 1. 总览
本实现采用“HTTP 发送 + WebSocket 推送”的模式：
- 发送消息仍走 HTTP 接口，确保业务落库稳定可追踪。
- 接收消息通过 WS 实时推送，提升对端体验。
- 离线补发基于 `server_status` 进行投递状态管理。

## 2. 统一消息结构
服务端推送统一包装为：
```json
{
  "type": "CHAT_MESSAGE",
  "data": { ... },
  "ts": 1730000000000
}
```

## 3. 消息类型
- `SYS_MESSAGE`：系统通知（预约等），前端会 toast，并增加系统红点。
- `CHAT_MESSAGE`：单条聊天消息推送。
- `CHAT_OFFLINE`：离线补发（批量），`data.messages` 为消息数组。

## 4. 后端流程
### 4.1 发送消息（在线/离线统一路径）
1) 客户端 HTTP 调用 `/chat/message/send`  
2) 服务端落库 `chat_message`  
3) 更新 `chat_session` 快照 + 未读数  
4) 通过 WS 推送 `CHAT_MESSAGE`  
5) 若推送成功，将 `server_status` 更新为 `2`（已投递）

### 4.2 离线补发
1) 用户建立 WS 连接  
2) 服务端查询未读且未投递消息：  
   - `to_user_id = userId`  
   - `is_read = 0`  
   - `server_status = 1` 或 `NULL`  
3) 推送 `CHAT_OFFLINE`（最多 50 条）  
4) 推送成功后批量更新 `server_status = 2`

## 5. 前端处理
### 5.1 WS 入口
前端入口：`/ws/notify?token=...`  
文件：`h5/src/utils/websocket.js`

### 5.2 消息处理
- `SYS_MESSAGE`：toast + `sysUnread +1`  
- `CHAT_MESSAGE`：`chatUnread +1`  
- `CHAT_OFFLINE`：`chatUnread +N`

### 5.3 页面联动
聊天页：
- 收到 `CHAT_MESSAGE`/`CHAT_OFFLINE` 后，若属于当前会话：
  - 追加到消息列表
  - 调用 `readSession` 标记已读
  - 本地 `chatUnread -N`

会话列表页：
- 收到 WS 后，更新对应会话的 `lastMsg`/`lastMsgTime` 与 `unreadCount`

## 6. 时序图
### 6.1 在线实时推送
```mermaid
sequenceDiagram
    participant A as 客户端A
    participant S as 服务端
    participant DB as 数据库
    participant B as 客户端B

    A->>S: POST /chat/message/send
    S->>DB: 保存 chat_message
    S->>DB: 更新 chat_session 未读数/快照
    S->>B: WS 推送 CHAT_MESSAGE
    B->>B: 更新会话/红点
    B->>S: POST /chat/message/read
    S->>DB: 清未读 + 标记已读
```

### 6.2 离线补发
```mermaid
sequenceDiagram
    participant A as 客户端A
    participant S as 服务端
    participant DB as 数据库
    participant B as 客户端B

    A->>S: POST /chat/message/send
    S->>DB: 保存 chat_message (server_status=1)
    Note over B: B 离线
    B->>S: WS 连接建立
    S->>DB: 查询未读且未投递消息
    S->>B: WS 推送 CHAT_OFFLINE
    B->>B: 批量更新会话/红点
    S->>DB: 批量更新 server_status=2
```

## 7. 关键字段约定
- `server_status`：  
  - `1` 待投递  
  - `2` 已投递  
  - `NULL` 视为待投递（兼容历史数据）

