/**
 * AI 对话模块 - 流事件 Reducer
 *
 * 单一 reducer：根据事件更新消息的 segments 与状态
 *
 * @module ai/domain/applyStreamEvent
 */

import { renderMarkdown } from '../infra/markdown'
import type { AiMessage, AiStreamEvent, HouseCardData } from './types'

export function applyStreamEvent(msg: AiMessage, event: AiStreamEvent): void {
  switch (event.type) {
    case 'text': {
      const chunk = String(event.data ?? '')
      if (!chunk) return
      const last = msg.segments[msg.segments.length - 1]
      if (last?.kind === 'text') {
        last.content += chunk
        last.html = renderMarkdown(last.content)
      } else {
        msg.segments.push({
          kind: 'text',
          content: chunk,
          html: renderMarkdown(chunk)
        })
      }
      return
    }
    case 'card':
      msg.segments.push({ kind: 'card', data: event.data as HouseCardData })
      return
    case 'error':
      msg.segments.push({ kind: 'error', message: String(event.data ?? 'AI 返回异常') })
      msg.status = 'error'
      return
    case 'done':
      msg.status = 'done'
      return
  }
}

/** 创建空的 AI 消息 */
export function createEmptyAiMessage(id: string, sessionId: string): AiMessage {
  return {
    id,
    sessionId,
    role: 'ai',
    status: 'streaming',
    ts: Date.now(),
    segments: []
  }
}

/** 生成唯一 ID */
export function generateId(prefix = ''): string {
  const ts = Date.now().toString(36)
  const rnd = Math.random().toString(36).slice(2, 8)
  return prefix ? `${prefix}_${ts}_${rnd}` : `${ts}_${rnd}`
}
