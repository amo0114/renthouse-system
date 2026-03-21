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
  AiPart,
  AiMessageWithParts,
  StreamPhase,
  StreamState,
  HistoryState,
  AiStreamEvent,
  MarkdownTextPart,
  HouseCardPart,
  ActionButtonsPart,
  CitationListPart,
  ErrorNoticePart
} from '../domain/types'
import {
  generateId,
  createEmptyAiMessage,
  createEmptyPart,
  applyStreamEvent,
  type StreamContext
} from '../domain/applyStreamEvent'
import {
  createAiSession,
  listAiSessions,
  listAiSessionMessages,
  updateAiSessionTitle,
  deleteAiSession
} from '../infra/aiRepository'
import { createSseClient } from '../infra/sseClient'
import { safeMarkdownToHtml, createMarkdownPipeline } from '../infra/markdown'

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

  /** Part 映射表 */
  const partMap = reactive<Record<string, AiPart>>({})

  // Markdown 渲染管线
  const mdPipeline = createMarkdownPipeline({
    onRendered: (partId, html) => {
      const part = partMap[partId]
      if (part?.type === 'markdown_text') {
        part.html = html
      }
    }
  })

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

  /** 当前会话的消息列表（带 parts） */
  const activeMessages = computed<AiMessageWithParts[]>(() => {
    const sessionId = activeSessionId.value
    if (!sessionId) return []
    const ids = messageOrderBySession[sessionId] || []
    return ids
      .map(id => messageMap[id])
      .filter(Boolean)
      .map(msg => enrichMessage(msg))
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
          const msg: AiMessage = {
            id: msgId,
            sessionId,
            role: 'user',
            status: 'done',
            ts: timestamp,
            partIds: [],
            content: item.content || ''
          }
          messageMap[msgId] = msg
          ids.push(msgId)
        } else {
          const aiMsgId = msgId
          const msg: AiMessage = {
            id: aiMsgId,
            sessionId,
            role: 'ai',
            status: 'done',
            ts: timestamp,
            partIds: []
          }

          const partId = `part_${aiMsgId}`
          if (!partMap[partId]) {
            const part: MarkdownTextPart = {
              id: partId,
              type: 'markdown_text',
              status: 'done',
              rawText: item.content || '',
              html: safeMarkdownToHtml(item.content || '')
            }
            partMap[partId] = part
          }
          msg.partIds.push(partId)

          messageMap[aiMsgId] = msg
          ids.push(aiMsgId)

          if (item.cards && item.cards.length > 0) {
            item.cards.forEach((card: any, i: number) => {
              const cardPartId = `card_${aiMsgId}_${i}`
              if (!partMap[cardPartId]) {
                partMap[cardPartId] = {
                  id: cardPartId,
                  type: 'house_card',
                  status: 'done',
                  data: card
                }
              }
              msg.partIds.push(cardPartId)
            })
          }
        }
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
   * 发送问题
   */
  async function sendQuestion(question: string): Promise<{ userMsgId: string; aiMsgId: string } | null> {
    if (!canSend.value) return null
    const trimmedQuestion = question.trim()
    if (!trimmedQuestion) return null

    try {
      const sessionId = await ensureSession()

      const userMsgId = generateId('u')
      const userMsg: AiMessage = {
        id: userMsgId,
        sessionId,
        role: 'user',
        status: 'done',
        ts: Date.now(),
        partIds: [],
        content: trimmedQuestion
      }
      messageMap[userMsgId] = userMsg
      appendMessageToSession(sessionId, userMsgId)

      const aiMsgId = generateId('m')
      const aiMsg: AiMessage = {
        id: aiMsgId,
        sessionId,
        role: 'ai',
        status: 'streaming',
        ts: Date.now(),
        partIds: []
      }
      messageMap[aiMsgId] = aiMsg
      appendMessageToSession(sessionId, aiMsgId)

      streamState.phase = 'sending'
      streamState.sessionId = sessionId
      streamState.messageId = aiMsgId
      streamState.error = null

      const ctx = createStreamContext(sessionId, aiMsgId)

      const controller = sseClient.connect(
        '/ai/stream/v2',
        { question: trimmedQuestion, sessionId },
        {
          onEvent: (event: AiStreamEvent, version: number) => {
            if (!sseClient.isCurrent(version)) return
            applyStreamEvent(ctx, event)
          },
          onDone: (version: number) => {
            if (!sseClient.isCurrent(version)) return
            handleStreamDone(sessionId, ctx.messageId || aiMsgId)
          },
          onError: (error: Error, version: number) => {
            if (!sseClient.isCurrent(version)) return
            handleStreamError(sessionId, ctx.messageId || aiMsgId, error.message)
          }
        }
      )

      streamState.abortController = controller
      patchSessionPreview(sessionId, trimmedQuestion)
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
    mdPipeline.flush()

    const activeMessageId = streamState.messageId
    if (activeMessageId) {
      const msg = messageMap[activeMessageId]
      if (msg) {
        if (msg.partIds.length === 0) {
          removeMessageFromSession(msg.sessionId, activeMessageId)
        } else {
          msg.partIds.forEach((pid) => {
            const part = partMap[pid]
            if (part) part.status = 'done'
          })
          if (msg.status === 'streaming') {
            msg.status = 'done'
          }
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
      msgIds.forEach(id => {
        const msg = messageMap[id]
        if (msg) {
          msg.partIds.forEach(pid => delete partMap[pid])
          delete messageMap[id]
        }
      })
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
    const msg = messageMap[messageId]
    if (!msg || msg.role !== 'ai') return
    const sessionId = msg.sessionId
    const ids = messageOrderBySession[sessionId] || []
    const msgIndex = ids.indexOf(messageId)
    if (msgIndex <= 0) return
    const userMsg = messageMap[ids[msgIndex - 1]]
    if (!userMsg || userMsg.role !== 'user' || !userMsg.content) return
    msg.partIds.forEach(pid => delete partMap[pid])
    delete messageMap[messageId]
    ids.splice(msgIndex, 1)
    await sendQuestion(userMsg.content)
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

    const msg = messageMap[msgId]
    if (msg) {
      msg.partIds.forEach((pid) => delete partMap[pid])
      delete messageMap[msgId]
    }
  }

  function enrichMessage(msg: AiMessage): AiMessageWithParts {
    return { ...msg, parts: msg.partIds.map(pid => partMap[pid]).filter(Boolean) }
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

  function createStreamContext(sessionId: string, initialMessageId: string): StreamContext {
    let currentMessageId = initialMessageId
    let originalMessageId = initialMessageId
    const resolveScopedPartId = (mid: string, pid: string) => (mid ? `${mid}::${pid}` : pid)

    return {
      sessionId,
      get messageId() { return currentMessageId },
      phase: streamState.phase,
      setMessageId: (id: string) => {
        if (id !== currentMessageId && originalMessageId === currentMessageId) {
          const oldMsg = messageMap[originalMessageId]
          if (oldMsg) {
            const newMsg = { ...oldMsg, id }
            messageMap[id] = newMsg
            const msgIds = messageOrderBySession[sessionId]
            if (msgIds) {
              const idx = msgIds.indexOf(originalMessageId)
              if (idx > -1) msgIds[idx] = id
            }
            delete messageMap[originalMessageId]
            originalMessageId = id
          }
        }
        currentMessageId = id
        streamState.messageId = id
      },
      createMessage: (id: string, sid: string) => {
        if (messageMap[id]) return messageMap[id]
        const msg = createEmptyAiMessage(id, sid)
        messageMap[id] = msg
        appendMessageToSession(sid, id)
        return msg
      },
      findMessage: (id: string) => messageMap[id],
      findPart: (mid: string, pid: string) => {
        const msg = messageMap[mid]
        if (!msg) return undefined
        return partMap[resolveScopedPartId(mid, pid)]
      },
      createPart: (mid: string, pid: string, type: AiPart['type']) => {
        const scopedPartId = resolveScopedPartId(mid, pid)
        const existingPart = partMap[scopedPartId]
        if (existingPart) return existingPart
        const part = createEmptyPart(scopedPartId, type)
        partMap[scopedPartId] = part
        const msg = messageMap[mid]
        if (msg && !msg.partIds.includes(scopedPartId)) msg.partIds.push(scopedPartId)
        return part
      },
      appendPartDelta: (mid: string, pid: string, delta: string) => {
        const scopedPartId = resolveScopedPartId(mid, pid)
        const part = partMap[scopedPartId]
        if (part?.type === 'markdown_text') {
          part.rawText += delta
          mdPipeline.enqueue(scopedPartId, part.rawText, false)
        }
      },
      updatePartData: (mid: string, pid: string, data: Record<string, unknown>) => {
        const scopedPartId = resolveScopedPartId(mid, pid)
        const part = partMap[scopedPartId]
        if (part && part.type !== 'markdown_text') {
          (part as HouseCardPart | ActionButtonsPart | CitationListPart | ErrorNoticePart).data = {
            ...((part as HouseCardPart | ActionButtonsPart | CitationListPart | ErrorNoticePart).data || {}),
            ...data
          }
        }
      },
      finalizePart: (mid: string, pid: string) => {
        const scopedPartId = resolveScopedPartId(mid, pid)
        const part = partMap[scopedPartId]
        if (part) {
          part.status = 'done'
          if (part.type === 'markdown_text') {
            mdPipeline.enqueue(scopedPartId, part.rawText, true)
          }
        }
      },
      finalizeMessage: (mid: string) => {
        const msg = messageMap[mid]
        if (msg) msg.status = 'done'
      },
      appendErrorPart: (mid: string | null, message: string) => {
        const actualMid = mid || currentMessageId
        const msg = actualMid ? messageMap[actualMid] : null
        const partId = generateId('err')
        partMap[partId] = { id: partId, type: 'error_notice', status: 'done', data: { message } }
        if (msg) { msg.partIds.push(partId); msg.status = 'error' }
      },
      setPhase: (phase: StreamPhase) => { streamState.phase = phase }
    }
  }

  function handleStreamDone(_sessionId: string, messageId: string): void {
    mdPipeline.flush()
    const msg = messageMap[messageId]
    if (msg) msg.status = 'done'
    streamState.phase = 'done'
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null
    fetchSessions(true)
  }

  function handleStreamError(_sessionId: string, messageId: string, errorMsg: string): void {
    mdPipeline.flush()
    const msg = messageMap[messageId]
    if (msg) {
      msg.status = 'error'
      const partId = generateId('err')
      partMap[partId] = { id: partId, type: 'error_notice', status: 'done', data: { message: errorMsg || '网络错误' } }
      msg.partIds.push(partId)
    }
    streamState.phase = 'error'
    streamState.error = errorMsg
    streamState.abortController = null
    streamState.messageId = null
    streamState.sessionId = null
  }

  return {
    sessionOrder, sessionOrderList, sessionMap, activeSessionId, messageOrderBySession,
    messageMap, partMap, streamState, historyStateBySession,
    activeSession, currentSessionTitle, activeMessages, canSend, isBusy, isStreaming,
    activeHistoryState,
    bootstrap, fetchSessions, ensureSession, switchSession, createNewSession,
    fetchRecentHistory, loadMoreHistory, sendQuestion, cancelStreaming,
    renameSession, deleteSessionById, regenerate
  }
})

export type AiChatStore = ReturnType<typeof useAiChatStore>
