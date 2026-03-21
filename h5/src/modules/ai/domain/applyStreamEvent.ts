/**
 * AI 对话模块 - 流事件 Reducer
 *
 * 纯函数处理 SSE 事件，更新消息和 Part 状态
 *
 * @module ai/domain/applyStreamEvent
 */

import type {
  AiStreamEvent,
  AiPart,
  AiMessage,
  StreamPhase,
  HouseCardPart,
  ActionButtonsPart,
  CitationListPart,
  ErrorNoticePart
} from './types'

/**
 * 流上下文（提供状态访问和更新能力）
 */
export interface StreamContext {
  sessionId: string
  messageId: string | null
  phase: StreamPhase
  setMessageId: (id: string) => void
  createMessage: (id: string, sessionId: string) => AiMessage
  findMessage: (id: string) => AiMessage | undefined
  findPart: (messageId: string, partId: string) => AiPart | undefined
  createPart: (messageId: string, partId: string, type: AiPart['type']) => AiPart
  appendPartDelta: (messageId: string, partId: string, delta: string) => void
  updatePartData: (messageId: string, partId: string, data: Record<string, unknown>) => void
  finalizePart: (messageId: string, partId: string) => void
  finalizeMessage: (messageId: string) => void
  appendErrorPart: (messageId: string | null, message: string) => void
  setPhase: (phase: StreamPhase) => void
}

/**
 * 应用流事件到状态
 *
 * @param ctx - 流上下文
 * @param event - SSE 事件
 */
export function applyStreamEvent(ctx: StreamContext, event: AiStreamEvent): void {
  switch (event.event) {
    case 'message.start':
      handleMessageStart(ctx, event)
      break
    case 'part.start':
      handlePartStart(ctx, event)
      break
    case 'part.delta':
      handlePartDelta(ctx, event)
      break
    case 'part.done':
      handlePartDone(ctx, event)
      break
    case 'message.done':
      handleMessageDone(ctx, event)
      break
    case 'error':
      handleError(ctx, event)
      break
  }
}

/**
 * 处理消息开始事件
 * 注意：如果前端已创建占位消息，需要更新该消息的 ID 而非创建新消息
 */
function handleMessageStart(
  ctx: StreamContext,
  event: { event: 'message.start'; messageId: string }
): void {
  const newMessageId = event.messageId

  // 检查是否已有占位消息（前端预创建的）
  const existingMsg = ctx.findMessage(ctx.messageId || '')
  if (existingMsg && existingMsg.status === 'streaming' && existingMsg.partIds.length === 0) {
    // 前端已创建空占位消息，更新其 ID 为后端返回的 ID
    ctx.setMessageId(newMessageId)
    // 标记旧消息 ID 为需要替换（由上层 store 处理）
    ctx.setPhase('streaming')
    return
  }

  // 没有占位消息，正常创建新消息
  ctx.setMessageId(newMessageId)
  ctx.createMessage(newMessageId, ctx.sessionId)
  ctx.setPhase('streaming')
}

/**
 * 处理 Part 开始事件
 */
function handlePartStart(
  ctx: StreamContext,
  event: { event: 'part.start'; messageId: string; partId: string; partType: AiPart['type'] }
): void {
  const { messageId, partId, partType } = event
  // 优先使用事件中的 messageId，否则使用上下文中的
  const effectiveMessageId = messageId || ctx.messageId || ''

  // 确保 messageId 已设置
  if (!ctx.messageId && effectiveMessageId) {
    ctx.setMessageId(effectiveMessageId)
    // 检查消息是否存在，不存在则创建
    if (!ctx.findMessage(effectiveMessageId)) {
      ctx.createMessage(effectiveMessageId, ctx.sessionId)
    }
  }

  ctx.createPart(effectiveMessageId, partId, partType)
  ctx.setPhase('streaming')
}

/**
 * 处理 Part 增量事件
 */
function handlePartDelta(
  ctx: StreamContext,
  event: { event: 'part.delta'; messageId: string; partId: string; payload: { text?: string } }
): void {
  const { partId, payload } = event
  // 优先使用事件中的 messageId，否则使用上下文中的
  const effectiveMessageId = event.messageId || ctx.messageId || ''

  // 确保 messageId 已设置
  if (!ctx.messageId && effectiveMessageId) {
    ctx.setMessageId(effectiveMessageId)
    if (!ctx.findMessage(effectiveMessageId)) {
      ctx.createMessage(effectiveMessageId, ctx.sessionId)
    }
  }

  const part = ctx.findPart(effectiveMessageId, partId)
  if (part && part.type === 'markdown_text' && payload.text) {
    ctx.appendPartDelta(effectiveMessageId, partId, payload.text)
  } else {
    ctx.updatePartData(effectiveMessageId, partId, payload)
  }
}

/**
 * 处理 Part 完成事件
 */
function handlePartDone(
  ctx: StreamContext,
  event: { event: 'part.done'; messageId: string; partId: string; payload?: Record<string, unknown> }
): void {
  const { partId, payload } = event
  const effectiveMessageId = event.messageId || ctx.messageId || ''

  if (payload) {
    ctx.updatePartData(effectiveMessageId, partId, payload)
  }
  ctx.finalizePart(effectiveMessageId, partId)
}

/**
 * 处理消息完成事件
 */
function handleMessageDone(
  ctx: StreamContext,
  event: { event: 'message.done'; messageId: string }
): void {
  const effectiveMessageId = event.messageId || ctx.messageId || ''
  ctx.finalizeMessage(effectiveMessageId)
  ctx.setPhase('done')
}

/**
 * 处理错误事件
 */
function handleError(
  ctx: StreamContext,
  event: { event: 'error'; messageId?: string; payload?: { message: string } }
): void {
  const message = event.payload?.message || 'AI 返回异常'
  const effectiveMessageId = event.messageId || ctx.messageId || ''
  ctx.appendErrorPart(effectiveMessageId, message)
  ctx.setPhase('error')
}

// ==================== 纯工具函数 ====================

/**
 * 生成唯一 ID
 */
export function generateId(prefix = ''): string {
  const timestamp = Date.now().toString(36)
  const random = Math.random().toString(36).slice(2, 8)
  return prefix ? `${prefix}_${timestamp}_${random}` : `${timestamp}_${random}`
}

/**
 * 创建空的 AI 消息
 */
export function createEmptyAiMessage(id: string, sessionId: string): AiMessage {
  return {
    id,
    sessionId,
    role: 'ai',
    status: 'streaming',
    ts: Date.now(),
    partIds: []
  }
}

/**
 * 创建空的 Part
 */
export function createEmptyPart(id: string, type: AiPart['type']): AiPart {
  const base = {
    id,
    type,
    status: 'streaming' as const
  }

  switch (type) {
    case 'markdown_text':
      return { ...base, type: 'markdown_text', rawText: '', html: '' }
    case 'house_card':
      return { ...base, type: 'house_card', data: { houseId: '', title: '' } }
    case 'action_buttons':
      return { ...base, type: 'action_buttons', data: { buttons: [] } }
    case 'citation_list':
      return { ...base, type: 'citation_list', data: { items: [] } }
    case 'error_notice':
      return { ...base, type: 'error_notice', data: { message: '' } }
    default:
      return { ...base, type: 'markdown_text', rawText: '', html: '' }
  }
}

/**
 * 合并 Part 数据
 * 注意：仅适用于带有 data 属性的 Part 类型
 */
export function mergePartData<T extends HouseCardPart | ActionButtonsPart | CitationListPart | ErrorNoticePart>(
  part: T,
  data: Record<string, unknown>
): T {
  return {
    ...part,
    data: { ...(part.data || {}), ...data }
  } as T
}
