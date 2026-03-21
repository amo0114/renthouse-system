/**
 * AI 对话模块 - 核心类型定义
 *
 * @module ai/domain/types
 */

// ==================== 流状态 ====================

/**
 * 流式响应阶段
 */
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

/**
 * AI 会话
 */
export interface AiSession {
  sessionId: string
  title: string
  lastPreview: string
  lastActiveAt: number
  msgCount: number
  createdAt?: number
}

// ==================== 消息 ====================

/**
 * 消息状态
 */
export type MessageStatus = 'pending' | 'streaming' | 'done' | 'error'

/**
 * 消息角色
 */
export type MessageRole = 'user' | 'ai'

/**
 * AI 消息
 */
export interface AiMessage {
  id: string
  sessionId: string
  role: MessageRole
  status: MessageStatus
  ts: number
  partIds: string[]
  /** 用户消息内容 */
  content?: string
}

/**
 * 带有 parts 的富消息（用于渲染）
 */
export interface AiMessageWithParts extends AiMessage {
  parts: AiPart[]
}

// ==================== Part（消息片段）====================

/**
 * Part 类型
 */
export type AiPartType =
  | 'markdown_text'
  | 'house_card'
  | 'action_buttons'
  | 'citation_list'
  | 'error_notice'

/**
 * Part 状态
 */
export type PartStatus = 'streaming' | 'done'

/**
 * 基础 Part 接口
 */
export interface AiPartBase {
  id: string
  type: AiPartType
  status: PartStatus
}

/**
 * Markdown 文本 Part
 */
export interface MarkdownTextPart extends AiPartBase {
  type: 'markdown_text'
  rawText: string
  html: string
}

/**
 * 房源卡片 Part
 */
export interface HouseCardPart extends AiPartBase {
  type: 'house_card'
  data: {
    houseId: string | number
    title: string
    coverUrl?: string
    district?: string
    roomType?: string
    area?: number | string
    monthlyRent?: number | string
    [key: string]: unknown
  }
}

/**
 * 操作按钮 Part
 */
export interface ActionButtonsPart extends AiPartBase {
  type: 'action_buttons'
  data: {
    buttons: Array<{
      key: string
      label: string
      action?: string
      payload?: Record<string, unknown>
    }>
  }
}

/**
 * 引用列表 Part
 */
export interface CitationListPart extends AiPartBase {
  type: 'citation_list'
  data: {
    items: Array<{
      title?: string
      url: string
    }>
  }
}

/**
 * 错误提示 Part
 */
export interface ErrorNoticePart extends AiPartBase {
  type: 'error_notice'
  data: {
    message: string
  }
}

/**
 * Part 联合类型
 */
export type AiPart =
  | MarkdownTextPart
  | HouseCardPart
  | ActionButtonsPart
  | CitationListPart
  | ErrorNoticePart

// ==================== SSE 事件 ====================

/**
 * SSE 事件基础接口
 */
export interface AiStreamEventBase {
  version?: string
  ts?: number
}

/**
 * 消息开始事件
 */
export interface MessageStartEvent extends AiStreamEventBase {
  event: 'message.start'
  messageId: string
}

/**
 * Part 开始事件
 */
export interface PartStartEvent extends AiStreamEventBase {
  event: 'part.start'
  messageId: string
  partId: string
  partType: AiPartType
}

/**
 * Part 增量事件
 */
export interface PartDeltaEvent extends AiStreamEventBase {
  event: 'part.delta'
  messageId: string
  partId: string
  payload: {
    text?: string
    [key: string]: unknown
  }
}

/**
 * Part 完成事件
 */
export interface PartDoneEvent extends AiStreamEventBase {
  event: 'part.done'
  messageId: string
  partId: string
  payload?: Record<string, unknown>
}

/**
 * 消息完成事件
 */
export interface MessageDoneEvent extends AiStreamEventBase {
  event: 'message.done'
  messageId: string
}

/**
 * 错误事件
 */
export interface ErrorEvent extends AiStreamEventBase {
  event: 'error'
  messageId?: string
  payload?: {
    message: string
    code?: string
  }
}

/**
 * SSE 事件联合类型
 */
export type AiStreamEvent =
  | MessageStartEvent
  | PartStartEvent
  | PartDeltaEvent
  | PartDoneEvent
  | MessageDoneEvent
  | ErrorEvent

// ==================== Store 状态 ====================

/**
 * 流状态
 */
export interface StreamState {
  phase: StreamPhase
  sessionId: string | null
  messageId: string | null
  abortController: AbortController | null
  error: string | null
}

/**
 * 历史加载状态
 */
export interface HistoryState {
  loading: boolean
  loaded: boolean
  cursor: string | null
  hasMore: boolean
  error: string | null
}

// ==================== API 响应 ====================

/**
 * 会话列表响应
 */
export interface SessionListResponse {
  list: AiSession[]
  total?: number
  hasMore?: boolean
}

/**
 * 历史消息响应
 */
export interface HistoryMessageResponse {
  list: Array<{
    id?: string
    role: 'user' | 'assistant' | 'system'
    content: string
    cards?: Array<HouseCardPart['data']>
    createdAt?: number
  }>
  hasMore?: boolean
}

// ==================== 工具类型 ====================

/**
 * 提取 Part 的 data 类型
 */
export type PartData<T extends AiPart> = T extends { data: infer D } ? D : never

/**
 * 按 Part 类型筛选
 */
export type PartByType<T extends AiPartType> = Extract<AiPart, { type: T }>
