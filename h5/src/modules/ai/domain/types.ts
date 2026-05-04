/**
 * AI 对话模块 - 核心类型定义
 *
 * @module ai/domain/types
 */

// ==================== 流阶段 ====================

export type StreamPhase =
  | 'idle'
  | 'session_preparing'
  | 'history_loading'
  | 'sending'
  | 'streaming'
  | 'done'
  | 'error'
  | 'cancelled'

// ==================== 会话 ====================

export interface AiSession {
  sessionId: string
  title: string
  lastPreview: string
  lastActiveAt: number
  msgCount: number
  createdAt?: number
}

// ==================== 消息 ====================

export type MessageStatus = 'pending' | 'streaming' | 'done' | 'error'
export type MessageRole = 'user' | 'ai'

export interface AiMessage {
  /** 稳定本地 ID，整个生命周期不变 */
  id: string
  /** 后端首事件返回的 messageId，仅记录，不参与 UI 寻址 */
  backendMessageId?: string
  sessionId: string
  role: MessageRole
  status: MessageStatus
  ts: number
  /** 时间线（按到达顺序追加） */
  segments: Segment[]
  /** 用户消息内容，仅 role==='user' 使用 */
  content?: string
}

// ==================== Segment（时间线条目）====================

export interface HouseCardData {
  houseId: string | number
  title: string
  coverUrl?: string
  district?: string
  roomType?: string
  area?: number | string
  monthlyRent?: number | string
  [key: string]: unknown
}

export type Segment =
  | { kind: 'text';  content: string; html: string }
  | { kind: 'card';  data: HouseCardData }
  | { kind: 'error'; message: string }

// ==================== SSE 事件（单一类型）====================

export interface AiStreamEvent {
  messageId: string
  type: 'text' | 'card' | 'error' | 'done'
  data: unknown
  ts?: number
}

// ==================== Store 状态 ====================

export interface StreamState {
  phase: StreamPhase
  sessionId: string | null
  messageId: string | null
  abortController: AbortController | null
  error: string | null
}

export interface HistoryState {
  loading: boolean
  loaded: boolean
  cursor: string | null
  hasMore: boolean
  error: string | null
}

// ==================== API 响应 ====================

export interface SessionListResponse {
  list: AiSession[]
  total?: number
  hasMore?: boolean
}

export interface HistoryMessageResponse {
  list: Array<{
    id?: string
    role: 'user' | 'assistant' | 'system'
    content: string
    cards?: HouseCardData[]
    createdAt?: number
  }>
  hasMore?: boolean
}
