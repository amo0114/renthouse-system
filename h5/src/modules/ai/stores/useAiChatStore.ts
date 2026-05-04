/**
 * AI 对话模块 - Pinia Store
 *
 * 管理会话列表、消息、流式状态等核心状态
 *
 * @module ai/stores/useAiChatStore
 */

import { defineStore } from 'pinia'
import { ref, reactive, computed } from 'vue'
import type {
  AiSession,
  AiMessage,
  Segment,
  HouseCardData,
  StreamState,
  HistoryState,
  AiStreamEvent
} from '../domain/types'
import {
  generateId,
  applyStreamEvent
} from '../domain/applyStreamEvent'
import {
  createAiSession,
  listAiSessions,
  listAiSessionMessages,
  updateAiSessionTitle,
  deleteAiSession
} from '../infra/aiRepository'
import { createSseClient } from '../infra/sseClient'
import { renderMarkdown } from '../infra/markdown'
import { notifyAuthInvalid } from '@/utils/auth'

// SSE 客户端实例
const sseClient = createSseClient()

export const useAiChatStore = defineStore('aiChat', () => {
  // ==================== State ====================

  /** 会话 ID 列表（按活跃时间倒序） */
  const sessionOrder = ref<string[]>([])

  /** 会话 ID 列表（响应式访问） */
  const sessionOrderList = computed(() => sessionOrder.value)

  /** 会话映射表 */
  const sessionMap = reactive<Record<string, AiSession>>({})

  /** 当前活跃会话 ID */
  const activeSessionId = ref<string | null>(null)

  /** 每个会话的消息 ID 列表 */
  const messageOrderBySession = reactive<Record<string, string[]>>({})

  /** 消息映射表 */
  const messageMap = reactive<Record<string, AiMessage>>({})

  /** 流状态 */
  const streamState = reactive<StreamState>({
    phase: 'idle',
    sessionId: null,
    messageId: null,
    abortController: null,
    error: null
  })

  /** 每个会话的历史加载状态 */
  const historyStateBySession = reactive<Record<string, HistoryState>>({})

  // ==================== Getters ====================

  /** 当前活跃会话 */
  const activeSession = computed<AiSession | null>(() => {
    if (!activeSessionId.value) return null
    return sessionMap[activeSessionId.value] || null
  })

  /** 当前会话标题 */
  const currentSessionTitle = computed<string>(() => {
    return activeSession.value?.title || '新聊天'
  })

  /** 当前会话的消息列表 */
  const activeMessages = computed<AiMessage[]>(() => {
    const sid = activeSessionId.value
    if (!sid) return []
    return (messageOrderBySession[sid] || [])
      .map(id => messageMap[id])
      .filter(Boolean)
  })

  /** 是否可以发送消息 */
  const canSend = computed<boolean>(() => {
    const phase = streamState.phase
    return phase === 'idle' || phase === 'done' || phase === 'error' || phase === 'cancelled'
  })

  /** 是否正在加载 */
  const isBusy = computed<boolean>(() => {
    const phase = streamState.phase
    return phase === 'streaming' || phase === 'sending' || phase === 'history_loading' || phase === 'session_preparing'
  })

  /** 是否正在流式输出 */
  const isStreaming = computed<boolean>(() => {
    return streamState.phase === 'streaming'
  })

  /** 当前历史加载状态 */
  const activeHistoryState = computed<HistoryState | null>(() => {
    if (!activeSessionId.value) return null
    return historyStateBySession[activeSessionId.value] || null
  })

  // ==================== Actions ====================

  /**
   * 初始化：加载会话列表
   */
  async function bootstrap(): Promise<void> {
    await fetchSessions(false)
  }

  /**
   * 拉取会话列表
   */
  async function fetchSessions(keepActive = true): Promise<void> {
    const prevActiveId = activeSessionId.value
    try {
      const res = await listAiSessions({ page: 1, size: 30 })
      const list = res?.data?.list || []
      sessionOrder.value = list.map((s: AiSession) => s.sessionId)
      list.forEach((session: AiSession) => {
        sessionMap[session.sessionId] = session
      })
      if (keepActive && prevActiveId && sessionOrder.value.includes(prevActiveId)) {
        activeSessionId.value = prevActiveId
        return
      }
      if (!keepActive && sessionOrder.value.length > 0) {
        activeSessionId.value = sessionOrder.value[0]
      }
    } catch (e) {
      console.error('Failed to fetch sessions:', e)
      throw e
    }
  }

  /**
   * 确保有活跃会话
   */
  async function ensureSession(): Promise<string> {
    if (activeSessionId.value) {
      return activeSessionId.value
    }
    try {
      streamState.phase = 'session_preparing'
      const res = await createAiSession()
      const session = res?.data
      if (!session?.sessionId) {
        throw new Error('创建会话失败')
      }
      const newSession: AiSession = {
        sessionId: session.sessionId,
        title: session.title || '新聊天',
        lastPreview: '',
        lastActiveAt: session.createdAt || Date.now(),
        msgCount: 0
      }
      sessionMap[newSession.sessionId] = newSession
      sessionOrder.value.unshift(newSession.sessionId)
      activeSessionId.value = newSession.sessionId
      historyStateBySession[newSession.sessionId] = createInitialHistoryState()
      streamState.phase = 'idle'
      return newSession.sessionId
    } catch (e) {
      streamState.phase = 'error'
      streamState.error = '创建会话失败'
      throw e
    }
  }

  /**
   * 切换会话
   */
  async function switchSession(sessionId: string): Promise<void> {
    if (streamState.phase === 'streaming' || streamState.phase === 'sending') {
      throw new Error('当前回复中，请稍后切换')
    }
    if (activeSessionId.value === sessionId) return

    activeSessionId.value = sessionId

    if (!messageOrderBySession[sessionId]) {
      messageOrderBySession[sessionId] = []
    }

    if (!historyStateBySession[sessionId]?.loaded) {
      await fetchRecentHistory(sessionId, 50)
    }
  }

  /**
   * 创建新会话
   */
  async function createNewSession(): Promise<string> {
    if (streamState.phase === 'streaming' || streamState.phase === 'sending') {
      throw new Error('当前回复中，请稍后新建')
    }
    try {
      streamState.phase = 'session_preparing'
      const res = await createAiSession()
      const session = res?.data
      if (!session?.sessionId) {
        throw new Error('创建失败')
      }
      const newSession: AiSession = {
        sessionId: session.sessionId,
        title: session.title || '新聊天',
        lastPreview: '',
        lastActiveAt: session.createdAt || Date.now(),
        msgCount: 0
      }
      sessionMap[newSession.sessionId] = newSession
      sessionOrder.value.unshift(newSession.sessionId)
      activeSessionId.value = newSession.sessionId
      messageOrderBySession[newSession.sessionId] = []
      historyStateBySession[newSession.sessionId] = createInitialHistoryState()
      streamState.phase = 'idle'
      return newSession.sessionId
    } catch (e) {
      streamState.phase = 'error'
      streamState.error = '创建失败'
      throw e
    }
  }

  /**
   * 加载最近历史消息
   */
  async function fetchRecentHistory(sessionId: string, limit = 50): Promise<void> {
    if (!sessionId) return

    const state = historyStateBySession[sessionId] || createInitialHistoryState()
    historyStateBySession[sessionId] = state

    if (state.loading || state.loaded) return

    state.loading = true
    streamState.phase = 'history_loading'

    try {
      const res = await listAiSessionMessages({ sessionId, page: 1, size: limit })
      const list = res?.data?.list || []
      const messages = Array.isArray(list) ? list : []
      const ids: string[] = []
      const existingMsgIds = new Set(messageOrderBySession[sessionId] || [])

      messages.forEach((item: any, index: number) => {
        const role = item.role === 'assistant' || item.role === 'system' ? 'ai' : 'user'
        const msgId = item.id || `history_${sessionId}_${index}`
        const timestamp = normalizeMessageTimestamp(item.createdAt)

        if (existingMsgIds.has(msgId)) {
          ids.push(msgId)
          return
        }

        if (role === 'user') {
          messageMap[msgId] = {
            id: msgId, sessionId, role: 'user',
            status: 'done', ts: timestamp, segments: [],
            content: item.content || ''
          }
        } else {
          const segments: Segment[] = []
          if (item.content) {
            segments.push({
              kind: 'text',
              content: item.content,
              html: renderMarkdown(item.content)
            })
          }
          if (item.cards?.length) {
            item.cards.forEach((card: HouseCardData) => {
              segments.push({ kind: 'card', data: card })
            })
          }
          messageMap[msgId] = {
            id: msgId, sessionId, role: 'ai',
            status: 'done', ts: timestamp, segments
          }
        }
        ids.push(msgId)
      })

      messageOrderBySession[sessionId] = ids
      state.loaded = true
      state.hasMore = res?.data?.hasMore || false
    } catch (e) {
      console.error('Failed to load history:', e)
      state.error = '加载失败'
    } finally {
      state.loading = false
      streamState.phase = 'idle'
    }
  }

  /**
   * 加载更多历史（分页）
   */
  async function loadMoreHistory(sessionId: string): Promise<void> {
    const state = historyStateBySession[sessionId]
    if (!state || state.loading || !state.hasMore) return
    console.log('loadMoreHistory not implemented yet')
  }

  /**
   * 内部：仅启动 AI 流式（不创建 user 消息）
   */
  async function startAssistantStream(sessionId: string, question: string): Promise<string> {
    const aiMsgId = generateId('m')
    messageMap[aiMsgId] = {
      id: aiMsgId, sessionId, role: 'ai',
      status: 'streaming', ts: Date.now(), segments: []
    }
    appendMessageToSession(sessionId, aiMsgId)

    streamState.phase = 'sending'
    streamState.messageId = aiMsgId
    streamState.error = null
    streamState.sessionId = sessionId

    const controller = sseClient.connect('/ai/stream/v2', { question, sessionId }, {
      onEvent: (e: AiStreamEvent, v: number) => {
        if (!sseClient.isCurrent(v)) return
        const msg = messageMap[aiMsgId]
        if (!msg) return
        if (!msg.backendMessageId && e.messageId) {
          msg.backendMessageId = e.messageId
        }
        applyStreamEvent(msg, e)
      },
      onDone: (v: number) => {
        if (!sseClient.isCurrent(v)) return
        handleStreamDone(sessionId, aiMsgId)
      },
      onError: (error: Error, v: number) => {
        if (!sseClient.isCurrent(v)) return
        handleStreamError(sessionId, aiMsgId, error)
      }
    })

    streamState.abortController = controller
    streamState.phase = 'streaming'
    return aiMsgId
  }

  /**
   * 发送问题
   */
  async function sendQuestion(question: string): Promise<{ userMsgId: string; aiMsgId: string } | null> {
    if (!canSend.value) return null
    const trimmed = question.trim()
    if (!trimmed) return null

    try {
      const sessionId = await ensureSession()

      const userMsgId = generateId('u')
      messageMap[userMsgId] = {
        id: userMsgId, sessionId, role: 'user',
        status: 'done', ts: Date.now(), segments: [], content: trimmed
      }
      appendMessageToSession(sessionId, userMsgId)
      patchSessionPreview(sessionId, trimmed)

      const aiMsgId = await startAssistantStream(sessionId, trimmed)
      return { userMsgId, aiMsgId }
    } catch (e) {
      console.error('sendQuestion error:', e)
      streamState.phase = 'error'
      streamState.error = e instanceof Error ? e.message : '发送失败'
      return null
    }
  }

  /**
   * 取消流式响应
   */
  function cancelStreaming(): void {
    sseClient.abort()

    const activeMessageId = streamState.messageId
    if (activeMessageId) {
      const msg = messageMap[activeMessageId]
      if (msg) {
        if (msg.segments.length === 0) {
          removeMessageFromSession(msg.sessionId, activeMessageId)
        } else {
          if (msg.status === 'streaming') msg.status = 'done'
        }
      }
    }

    streamState.phase = 'idle'
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null
    streamState.error = null
  }

  /**
   * 重命名会话
   */
  async function renameSession(sessionId: string, title: string): Promise<void> {
    try {
      await updateAiSessionTitle({ sessionId, title })
      if (sessionMap[sessionId]) {
        sessionMap[sessionId].title = title
      }
    } catch (e) {
      console.error('Failed to rename session:', e)
      throw e
    }
  }

  /**
   * 删除会话
   */
  async function deleteSessionById(sessionId: string): Promise<void> {
    try {
      await deleteAiSession(sessionId)
      delete sessionMap[sessionId]
      const idx = sessionOrder.value.indexOf(sessionId)
      if (idx > -1) sessionOrder.value.splice(idx, 1)

      const msgIds = messageOrderBySession[sessionId] || []
      msgIds.forEach(id => { delete messageMap[id] })
      delete messageOrderBySession[sessionId]
      delete historyStateBySession[sessionId]

      if (activeSessionId.value === sessionId) {
        activeSessionId.value = sessionOrder.value[0] || null
        if (activeSessionId.value && !historyStateBySession[activeSessionId.value]?.loaded) {
          fetchRecentHistory(activeSessionId.value, 50)
        }
      }
    } catch (e) {
      console.error('Failed to delete session:', e)
      throw e
    }
  }

  /**
   * 重新生成消息
   */
  async function regenerate(messageId: string): Promise<void> {
    if (!canSend.value) return
    const msg = messageMap[messageId]
    if (!msg || msg.role !== 'ai') return
    const sessionId = msg.sessionId
    const ids = messageOrderBySession[sessionId] || []
    const idx = ids.indexOf(messageId)
    if (idx <= 0) return
    const userMsg = messageMap[ids[idx - 1]]
    if (!userMsg || userMsg.role !== 'user' || !userMsg.content) return

    delete messageMap[messageId]
    ids.splice(idx, 1)
    await startAssistantStream(sessionId, userMsg.content)
  }

  // ==================== Helper Functions ====================

  function createInitialHistoryState(): HistoryState {
    return { loading: false, loaded: false, cursor: null, hasMore: false, error: null }
  }

  function appendMessageToSession(sessionId: string, msgId: string): void {
    if (!messageOrderBySession[sessionId]) messageOrderBySession[sessionId] = []
    messageOrderBySession[sessionId].push(msgId)
  }

  function removeMessageFromSession(sessionId: string, msgId: string): void {
    const msgIds = messageOrderBySession[sessionId]
    if (msgIds) {
      const idx = msgIds.indexOf(msgId)
      if (idx > -1) msgIds.splice(idx, 1)
    }

    if (messageMap[msgId]) {
      delete messageMap[msgId]
    }
  }

  function normalizeMessageTimestamp(value: unknown): number {
    if (typeof value === 'number' && Number.isFinite(value) && value > 0) {
      return value
    }

    if (typeof value === 'string' && value.trim()) {
      const parsed = Number(value)
      if (Number.isFinite(parsed) && parsed > 0) {
        return parsed
      }
    }

    return 0
  }

  function patchSessionPreview(sessionId: string, preview: string): void {
    const session = sessionMap[sessionId]
    if (session) {
      session.lastPreview = preview.slice(0, 50)
      session.lastActiveAt = Date.now()
      session.msgCount = (session.msgCount || 0) + 1
    }
  }

  function handleStreamDone(_sessionId: string, messageId: string): void {
    const msg = messageMap[messageId]
    if (msg && msg.status === 'streaming') msg.status = 'done'   // 防覆盖 error
    streamState.phase = msg?.status === 'error' ? 'error' : 'done'
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null
    fetchSessions(true)
  }

  function handleStreamError(_sessionId: string, messageId: string, error: Error): void {
    const msg = messageMap[messageId]
    if (msg) {
      msg.status = 'error'
      const text = error.name === 'UnauthorizedError'
        ? '登录已失效，请重新登录'
        : (error.message || '网络错误')
      msg.segments.push({ kind: 'error', message: text })
    }
    streamState.phase = 'error'
    streamState.error = error.message
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null

    if (error.name === 'UnauthorizedError') {
      notifyAuthInvalid(error.message)
    }
  }

  return {
    sessionOrder, sessionOrderList, sessionMap, activeSessionId, messageOrderBySession,
    messageMap, streamState, historyStateBySession,
    activeSession, currentSessionTitle, activeMessages, canSend, isBusy, isStreaming,
    activeHistoryState,
    bootstrap, fetchSessions, ensureSession, switchSession, createNewSession,
    fetchRecentHistory, loadMoreHistory, sendQuestion, cancelStreaming,
    renameSession, deleteSessionById, regenerate
  }
})

export type AiChatStore = ReturnType<typeof useAiChatStore>
