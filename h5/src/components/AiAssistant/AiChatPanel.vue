<template>
  <div class="ai-chat-panel">
    <div class="panel-header">
      <div class="header-info">
        <van-icon name="records" size="18" class="history-btn" @click="openSessionPopup" />
        <span class="ai-avatar">🤖</span>
        <div class="header-titles">
          <span class="ai-name">小寓·智能助手</span>
          <span class="session-title">{{ currentSessionTitle }}</span>
        </div>
      </div>
      <van-icon name="cross" size="18" color="#999" class="close-btn" @click="$emit('close')" />
    </div>

    <div class="panel-body" ref="msgListRef" @scroll="onBodyScroll">
      <!-- P2: 骨架屏 -->
      <div v-if="historyLoading" class="skeleton-wrap">
        <div v-for="i in 4" :key="i" :class="['skeleton-item', i % 2 === 0 ? 'sk-right' : 'sk-left']">
          <div class="skeleton-avatar"></div>
          <div class="skeleton-lines">
            <div class="skeleton-line" :style="{ width: (45 + i * 12) + '%' }"></div>
            <div class="skeleton-line" :style="{ width: (30 + i * 8) + '%' }"></div>
          </div>
        </div>
      </div>

      <!-- P2: 空状态欢迎页 -->
      <div class="msg-item ai" v-if="!historyLoading && messages.length === 0">
        <span class="msg-avatar">🤖</span>
        <div class="msg-bubble ai-bubble welcome-bubble">
          <div class="welcome-header">
            <span class="welcome-wave">👋</span>
            <span class="welcome-title">你好！我是小寓</span>
          </div>
          <div class="welcome-desc">你的智能租房助手，有什么可以帮你？</div>
          <div class="quick-tags">
            <span class="quick-tag" @click="sendQuick('帮我找朝阳区两室一厅5000以内的房子')">找房推荐</span>
            <span class="quick-tag" @click="sendQuick('押一付三是什么意思？')">租房问答</span>
            <span class="quick-tag" @click="sendQuick('怎么预约看房？')">预约指引</span>
            <span class="quick-tag" @click="sendQuick('租房签合同要注意什么？')">合同须知</span>
            <span class="quick-tag" @click="sendQuick('杭州有哪些便宜的房源？')">城市找房</span>
            <span class="quick-tag" @click="sendQuick('报修流程是怎样的？')">报修指南</span>
          </div>
        </div>
      </div>

      <!-- 消息列表 -->
      <template v-for="(msg, idx) in messages" :key="msg.id || idx">
        <!-- P2: 时间分割线 -->
        <div v-if="shouldShowTimeDivider(msg, idx)" class="time-divider">
          {{ formatMsgTime(msg.ts) }}
        </div>

        <div :class="['msg-item', msg.role]">
          <span class="msg-avatar" v-if="msg.role === 'ai'">🤖</span>
          <div :class="['msg-bubble', msg.role === 'ai' ? 'ai-bubble' : 'user-bubble']">
            <template v-if="msg.role === 'ai'">
              <component
                v-for="part in msg.parts"
                :key="part.id"
                :is="resolvePartRenderer(part.type)"
                :part="part"
              />
              <span v-if="msg.isStreaming" class="typing-cursor">▎</span>
              <!-- P1: 消息操作（复制 / 重新生成） -->
              <div v-if="!msg.isStreaming && msg.status === 'done'" class="msg-actions">
                <button class="msg-action-btn" type="button" @click="copyAiMessage(msg)">
                  <van-icon name="description" size="13" /> 复制
                </button>
                <button class="msg-action-btn" type="button" @click="regenerateMessage(msg)">
                  <van-icon name="replay" size="13" /> 重新生成
                </button>
              </div>
            </template>
            <span v-else>{{ msg.content }}</span>
          </div>
          <span class="msg-avatar" v-if="msg.role === 'user'">😊</span>
        </div>
      </template>

      <div class="msg-item ai" v-if="loading">
        <span class="msg-avatar">🤖</span>
        <div class="msg-bubble ai-bubble thinking-bubble">
          <div class="thinking-indicator">
            <span class="thinking-icon">✨</span>
            <span class="thinking-text">小寓正在思考中</span>
            <span class="thinking-dots">
              <span class="dot"></span>
              <span class="dot"></span>
              <span class="dot"></span>
            </span>
          </div>
        </div>
      </div>
    </div>

    <!-- P1: 回到底部悬浮按钮 -->
    <transition name="scroll-btn">
      <div v-show="showScrollBtn" class="scroll-bottom-btn" @click="scrollToBottom(true)">
        <van-icon name="arrow-down" size="16" />
      </div>
    </transition>

    <div class="panel-footer">
      <textarea
        ref="inputRef"
        v-model="inputVal"
        class="chat-input"
        placeholder="描述你的租房需求..."
        rows="1"
        maxlength="500"
        :disabled="loading || streaming || historyLoading"
        @keydown="onTextareaKeydown"
        @input="autoResizeTextarea"
        @compositionstart="onCompositionStart"
        @compositionend="onCompositionEnd"
        @focus="onInputFocus"
      ></textarea>
      <van-button
        type="primary"
        size="small"
        :disabled="!inputVal.trim() || loading || streaming || historyLoading"
        class="send-btn"
        @click="handleSend"
      >
        发送
      </van-button>
    </div>

    <!-- 会话列表侧边栏 -->
    <van-popup
      v-model:show="sessionPopupVisible"
      position="left"
      :style="{ width: '78%', height: '100%' }"
      closeable
    >
      <div class="session-panel">
        <div class="session-panel-header">
          <span class="session-panel-title">历史会话</span>
          <van-button size="mini" type="primary" plain @click="handleCreateSession">新建</van-button>
        </div>

        <div class="session-list" v-if="sessions.length > 0">
          <van-swipe-cell
            v-for="session in sessions"
            :key="session.sessionId"
            class="session-swipe-item"
          >
            <div
              :class="['session-item', { active: session.sessionId === activeSessionId }]"
              @click="switchSession(session)"
            >
              <div class="session-main">
                <div class="session-item-title">{{ session.title || '新会话' }}</div>
                <div class="session-item-preview">{{ session.lastPreview || '暂无消息' }}</div>
                <div class="session-item-time">{{ formatTime(session.lastActiveAt) }}</div>
              </div>
            </div>
            <template #right>
              <van-button square type="primary" text="改名" class="swipe-action-btn" @click="renameSession(session)" />
              <van-button square type="danger" text="删除" class="swipe-action-btn" @click="removeSession(session)" />
            </template>
          </van-swipe-cell>
        </div>

        <div v-else class="session-empty">暂无历史会话</div>
      </div>
    </van-popup>

    <!-- P1: Vant 改名弹窗（替代 window.prompt） -->
    <van-dialog
      v-model:show="renameDialogVisible"
      title="修改会话标题"
      show-cancel-button
      :before-close="confirmRename"
    >
      <div style="padding: 16px">
        <van-field
          v-model="renameInput"
          placeholder="请输入新标题"
          maxlength="30"
          clearable
        />
      </div>
    </van-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { showToast, showConfirmDialog } from 'vant'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import {
  aiChatStreamV2,
  createAiSession,
  listAiSessions,
  listAiSessionMessages,
  updateAiSessionTitle,
  deleteAiSession
} from '@/api/ai'
import MarkdownPart from './renderers/MarkdownPart.vue'
import HouseCardPart from './renderers/HouseCardPart.vue'
import ActionButtonsPart from './renderers/ActionButtonsPart.vue'
import CitationListPart from './renderers/CitationListPart.vue'
import UnknownPart from './renderers/UnknownPart.vue'

defineEmits(['close'])

marked.setOptions({
  breaks: true,
  gfm: true
})

// ==================== 状态 ====================

const messages = ref([])
const sessions = ref([])
const inputVal = ref('')
const loading = ref(false)
const streaming = ref(false)
const historyLoading = ref(false)
const sessionPopupVisible = ref(false)
const activeSessionId = ref('')
const showScrollBtn = ref(false)
const renameDialogVisible = ref(false)
const renameInput = ref('')

const msgListRef = ref(null)
const inputRef = ref(null)

let currentController = null
let activeAiMessageId = ''
let isNearBottom = true
let renamingSession = null
let isComposing = false

// ==================== Part 渲染器 ====================

const partRenderers = {
  markdown_text: MarkdownPart,
  house_card: HouseCardPart,
  action_buttons: ActionButtonsPart,
  citation_list: CitationListPart,
  error_notice: UnknownPart
}

const currentSessionTitle = computed(() => {
  const session = sessions.value.find((item) => item.sessionId === activeSessionId.value)
  return session?.title || '新会话'
})

const resolvePartRenderer = (type) => partRenderers[type] || UnknownPart

// ==================== 滚动控制 ====================

let scrollRafId = null

const scrollToBottom = (force = false) => {
  if (!force && !isNearBottom) return
  if (scrollRafId) return
  scrollRafId = requestAnimationFrame(() => {
    scrollRafId = null
    if (msgListRef.value) {
      msgListRef.value.scrollTop = msgListRef.value.scrollHeight
    }
    isNearBottom = true
    showScrollBtn.value = false
  })
}

const onBodyScroll = () => {
  if (!msgListRef.value) return
  const el = msgListRef.value
  isNearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 80
  showScrollBtn.value = !isNearBottom
}

const onInputFocus = () => {
  setTimeout(() => scrollToBottom(true), 300)
}

const onViewportResize = () => {
  if (!window.visualViewport) return
  const keyboardHeight = window.innerHeight - window.visualViewport.height
  const panel = document.querySelector('.ai-chat-panel')
  if (panel) {
    panel.style.setProperty('--keyboard-offset', `${keyboardHeight}px`)
  }
  scrollToBottom(true)
}

// ==================== Markdown 渲染 ====================

const renderMarkdown = (text) => {
  if (!text) return ''
  const raw = marked.parse(text)
  const html = typeof raw === 'string' ? raw : ''
  return DOMPurify.sanitize(html, {
    ALLOWED_TAGS: [
      'p', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
      'ul', 'ol', 'li', 'a', 'code', 'pre', 'blockquote',
      'table', 'thead', 'tbody', 'tr', 'th', 'td',
      'strong', 'em', 'del', 'hr', 'img', 'br', 'span', 'div'
    ],
    ALLOWED_ATTR: ['href', 'target', 'src', 'alt', 'class', 'style'],
    FORBID_TAGS: ['script', 'style', 'iframe'],
    FORBID_ATTR: ['onerror', 'onclick', 'onload', 'onmouseover']
  })
}

const dirtyMarkdownParts = new Set()
let markdownRenderTimer = null

const flushMarkdownRender = () => {
  dirtyMarkdownParts.forEach((part) => {
    part.html = renderMarkdown(part.rawText)
  })
  dirtyMarkdownParts.clear()
  markdownRenderTimer = null
  scrollToBottom()
}

const scheduleMarkdownRender = (part) => {
  dirtyMarkdownParts.add(part)
  if (markdownRenderTimer) return
  markdownRenderTimer = setTimeout(flushMarkdownRender, 33)
}

// ==================== 消息处理 ====================

const findMessageById = (id) => messages.value.find((msg) => msg.id === id)

const ensureAiMessage = (messageId) => {
  let msg = findMessageById(messageId)
  if (msg) return msg
  msg = {
    id: messageId,
    role: 'ai',
    status: 'streaming',
    isStreaming: true,
    ts: Date.now(),
    parts: []
  }
  messages.value.push(msg)
  return msg
}

const ensurePart = (msg, event) => {
  let part = msg.parts.find((p) => p.id === event.partId)
  if (part) return part
  part = {
    id: event.partId || `p_${Date.now()}`,
    type: event.partType || 'markdown_text',
    status: 'streaming',
    rawText: '',
    html: '',
    data: {}
  }
  msg.parts.push(part)
  return part
}

const appendErrorMessage = (message) => {
  const msg = activeAiMessageId ? findMessageById(activeAiMessageId) : null
  if (msg) {
    msg.isStreaming = false
    msg.parts.push({
      id: `err_${Date.now()}`,
      type: 'error_notice',
      status: 'done',
      rawText: '',
      html: '',
      data: { message }
    })
    return
  }
  messages.value.push({
    id: `m_${Date.now()}`,
    role: 'ai',
    status: 'error',
    isStreaming: false,
    ts: Date.now(),
    parts: [{
      id: `err_${Date.now()}`,
      type: 'error_notice',
      status: 'done',
      rawText: '',
      html: '',
      data: { message }
    }]
  })
}

const handleStreamEvent = (event) => {
  if (!event || !event.event) return

  if (event.event === 'message.start') {
    activeAiMessageId = event.messageId || `m_${Date.now()}`
    ensureAiMessage(activeAiMessageId)
    loading.value = false
    streaming.value = true
    scrollToBottom()
    return
  }

  const messageId = event.messageId || activeAiMessageId
  if (!messageId) return
  const msg = ensureAiMessage(messageId)
  activeAiMessageId = messageId

  if (event.event === 'part.start') {
    ensurePart(msg, event)
    loading.value = false
    streaming.value = true
    scrollToBottom()
    return
  }

  if (event.event === 'part.delta') {
    const part = ensurePart(msg, event)
    if (part.type === 'markdown_text') {
      part.rawText += event.payload?.text || ''
      scheduleMarkdownRender(part)
    } else {
      part.data = { ...(part.data || {}), ...(event.payload || {}) }
    }
    return
  }

  if (event.event === 'part.done') {
    const part = ensurePart(msg, event)
    part.status = 'done'
    if (part.type === 'markdown_text') {
      part.html = renderMarkdown(part.rawText)
    } else {
      part.data = { ...(part.data || {}), ...(event.payload || {}) }
    }
    scrollToBottom()
    return
  }

  if (event.event === 'message.done') {
    msg.status = 'done'
    msg.isStreaming = false
    streaming.value = false
    scrollToBottom()
    return
  }

  if (event.event === 'error') {
    msg.status = 'error'
    msg.isStreaming = false
    const part = ensurePart(msg, {
      partId: `err_${Date.now()}`,
      partType: 'error_notice'
    })
    part.type = 'error_notice'
    part.data = event.payload || { message: 'AI 返回异常' }
    streaming.value = false
    scrollToBottom()
  }
}

// ==================== 时间显示 ====================

const formatTime = (ts) => {
  if (!ts) return ''
  const d = new Date(Number(ts))
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  const hh = String(d.getHours()).padStart(2, '0')
  const mi = String(d.getMinutes()).padStart(2, '0')
  return `${mm}-${dd} ${hh}:${mi}`
}

const formatMsgTime = (ts) => {
  if (!ts) return ''
  const d = new Date(ts)
  const now = new Date()
  const hh = String(d.getHours()).padStart(2, '0')
  const mm = String(d.getMinutes()).padStart(2, '0')
  if (d.toDateString() === now.toDateString()) return `${hh}:${mm}`
  const month = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${month}-${day} ${hh}:${mm}`
}

const shouldShowTimeDivider = (msg, idx) => {
  if (!msg.ts) return false
  if (idx === 0) return true
  const prev = messages.value[idx - 1]
  if (!prev?.ts) return false
  return msg.ts - prev.ts > 5 * 60 * 1000
}

// ==================== 历史消息映射 ====================

const mapHistoryMessage = (item, index) => {
  const role = item.role === 'assistant' || item.role === 'system' ? 'ai' : 'user'
  if (role === 'user') {
    return {
      id: `history_u_${index}_${Date.now()}`,
      role: 'user',
      content: item.content || '',
      ts: null
    }
  }
  const raw = item.content || ''
  const parts = [{
    id: `history_p_${index}_${Date.now()}`,
    type: 'markdown_text',
    status: 'done',
    rawText: raw,
    html: renderMarkdown(raw),
    data: {}
  }]

  // 还原历史消息中的结构化房源卡片
  if (item.cards && item.cards.length > 0) {
    item.cards.forEach((card, i) => {
      parts.push({
        id: `history_card_${index}_${i}`,
        type: 'house_card',
        status: 'done',
        rawText: '',
        html: '',
        data: card
      })
    })
  }

  return {
    id: `history_a_${index}_${Date.now()}`,
    role: 'ai',
    status: 'done',
    isStreaming: false,
    ts: null,
    parts
  }
}

// ==================== 会话管理 ====================

const ensureSessionReady = async () => {
  if (activeSessionId.value) return
  const res = await createAiSession()
  const created = res?.data
  if (!created?.sessionId) {
    throw new Error('创建会话失败')
  }
  activeSessionId.value = created.sessionId
  sessions.value.unshift({
    sessionId: created.sessionId,
    title: created.title || '新会话',
    lastPreview: '',
    lastActiveAt: created.createdAt,
    msgCount: 0
  })
}

const loadSessionList = async (keepCurrent = true) => {
  const prev = activeSessionId.value
  const res = await listAiSessions({ page: 1, size: 30 })
  sessions.value = res?.data?.list || []
  if (!keepCurrent) return
  if (prev && sessions.value.some((item) => item.sessionId === prev)) {
    activeSessionId.value = prev
    return
  }
  activeSessionId.value = sessions.value[0]?.sessionId || ''
}

const loadSessionHistory = async (sessionId) => {
  if (!sessionId) {
    messages.value = []
    return
  }
  historyLoading.value = true
  try {
    const pageSize = 100
    const maxPages = 10
    let page = 1
    let hasMore = true
    let all = []

    while (hasMore && page <= maxPages) {
      const res = await listAiSessionMessages({ sessionId, page, size: pageSize })
      const list = res?.data?.list || []
      if (page === 1) {
        all = list
      } else {
        all = [...list, ...all]
      }
      hasMore = !!res?.data?.hasMore
      page += 1
    }

    messages.value = all.map((item, index) => mapHistoryMessage(item, index))
    await nextTick()
    scrollToBottom(true)
  } finally {
    historyLoading.value = false
  }
}

const openSessionPopup = async () => {
  try {
    await loadSessionList(true)
  } catch (e) {
    console.error(e)
  }
  sessionPopupVisible.value = true
}

const switchSession = async (session) => {
  if (!session?.sessionId) return
  if (streaming.value || loading.value) {
    showToast('当前会话回复中，请稍后切换')
    return
  }
  activeSessionId.value = session.sessionId
  sessionPopupVisible.value = false
  await loadSessionHistory(session.sessionId)
}

const handleCreateSession = async () => {
  if (streaming.value || loading.value) {
    showToast('当前会话回复中，请稍后新建')
    return
  }
  try {
    const res = await createAiSession()
    const created = res?.data
    if (!created?.sessionId) {
      showToast('创建失败，请重试')
      return
    }
    activeSessionId.value = created.sessionId
    messages.value = []
    await loadSessionList(true)
    sessionPopupVisible.value = false
  } catch (e) {
    console.error(e)
    showToast('创建失败，请重试')
  }
}

// P1: 用 van-dialog 替代 window.prompt
const renameSession = (session) => {
  renamingSession = session
  renameInput.value = session?.title || ''
  renameDialogVisible.value = true
}

const confirmRename = async (action) => {
  if (action !== 'confirm') return true
  const title = renameInput.value.trim()
  if (!title) {
    showToast('标题不能为空')
    return false
  }
  try {
    await updateAiSessionTitle({ sessionId: renamingSession.sessionId, title })
    await loadSessionList(true)
    showToast('修改成功')
    renamingSession = null
    return true
  } catch (e) {
    console.error(e)
    showToast('修改失败')
    return false
  }
}

// P1: 用 showConfirmDialog 替代 window.confirm
const removeSession = async (session) => {
  try {
    await showConfirmDialog({
      title: '删除会话',
      message: '确认删除该会话及所有消息？此操作不可恢复。'
    })
  } catch {
    return
  }
  const isDeletingActive = activeSessionId.value === session.sessionId
  try {
    await deleteAiSession(session.sessionId)
    await loadSessionList(false)
    if (isDeletingActive) {
      if (sessions.value.length > 0) {
        activeSessionId.value = sessions.value[0].sessionId
        await loadSessionHistory(activeSessionId.value)
      } else {
        activeSessionId.value = ''
        messages.value = []
      }
    }
    showToast('已删除')
  } catch (e) {
    console.error(e)
    showToast('删除失败')
  }
}

// ==================== 发送逻辑 ====================

const doSend = async (question, addUserMsg = true) => {
  try {
    await ensureSessionReady()
  } catch (e) {
    console.error(e)
    showToast('会话初始化失败，请稍后再试')
    return
  }

  if (addUserMsg) {
    messages.value.push({ id: `u_${Date.now()}`, role: 'user', content: question, ts: Date.now() })
  }
  loading.value = true
  streaming.value = false
  activeAiMessageId = ''
  scrollToBottom(true)

  currentController = aiChatStreamV2(
    { question, sessionId: activeSessionId.value },
    {
      onEvent(event) {
        handleStreamEvent(event)
      },
      async onDone() {
        flushMarkdownRender()
        if (!activeAiMessageId) {
          loading.value = false
          streaming.value = false
          const fallback = '抱歉，我暂时无法回答这个问题。'
          messages.value.push({
            id: `m_${Date.now()}`,
            role: 'ai',
            status: 'done',
            isStreaming: false,
            ts: Date.now(),
            parts: [{
              id: `p_${Date.now()}`,
              type: 'markdown_text',
              status: 'done',
              rawText: fallback,
              html: renderMarkdown(fallback),
              data: {}
            }]
          })
          scrollToBottom(true)
        }
        const msg = activeAiMessageId ? findMessageById(activeAiMessageId) : null
        if (msg) msg.isStreaming = false
        loading.value = false
        streaming.value = false
        currentController = null
        activeAiMessageId = ''
        scrollToBottom(true)
        await loadSessionList(true)
      },
      async onError(err) {
        console.error('AI stream error:', err)
        flushMarkdownRender()
        loading.value = false
        streaming.value = false
        appendErrorMessage('抱歉，网络出了点问题，请稍后再试。')
        currentController = null
        activeAiMessageId = ''
        scrollToBottom(true)
        await loadSessionList(true)
      }
    }
  )
}

const handleSend = () => {
  if (isComposing) return
  const question = inputVal.value.trim()
  if (!question || loading.value || streaming.value || historyLoading.value) return
  inputVal.value = ''
  if (inputRef.value) {
    inputRef.value.style.height = 'auto'
  }
  doSend(question)
}

const onTextareaKeydown = (e) => {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}

const onCompositionStart = () => { isComposing = true }
const onCompositionEnd = () => { isComposing = false }

const autoResizeTextarea = () => {
  const el = inputRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 100) + 'px'
}

const sendQuick = (text) => {
  inputVal.value = ''
  doSend(text)
}

// P1: 复制 AI 消息
const copyAiMessage = async (msg) => {
  const text = msg.parts?.map(p => p.rawText).filter(Boolean).join('\n') || ''
  if (!text) {
    showToast('暂无可复制内容')
    return
  }
  try {
    await navigator.clipboard.writeText(text)
    showToast('已复制到剪贴板')
  } catch {
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.cssText = 'position:fixed;opacity:0'
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
    showToast('已复制到剪贴板')
  }
}

// P1: 重新生成
const regenerateMessage = (msg) => {
  if (loading.value || streaming.value) return
  const idx = messages.value.indexOf(msg)
  if (idx < 1) return
  const userMsg = messages.value[idx - 1]
  if (userMsg?.role !== 'user') return
  const question = userMsg.content
  if (!question) return
  messages.value.splice(idx, 1)
  doSend(question, false)
}

// ==================== 生命周期 ====================

onMounted(async () => {
  // P0: 键盘弹起时自动调整滚动 + CSS变量
  if (window.visualViewport) {
    window.visualViewport.addEventListener('resize', onViewportResize)
  }

  try {
    await loadSessionList(false)
    if (!activeSessionId.value) {
      await ensureSessionReady()
    }
    await loadSessionHistory(activeSessionId.value)
    await loadSessionList(true)
  } catch (e) {
    console.error(e)
  }
})

onBeforeUnmount(() => {
  if (currentController) {
    currentController.abort()
    currentController = null
  }
  if (scrollRafId) {
    cancelAnimationFrame(scrollRafId)
    scrollRafId = null
  }
  if (markdownRenderTimer) {
    clearTimeout(markdownRenderTimer)
    markdownRenderTimer = null
  }
  if (window.visualViewport) {
    window.visualViewport.removeEventListener('resize', onViewportResize)
  }
})
</script>

<style scoped lang="scss">
.ai-chat-panel {
  --keyboard-offset: 0px;
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  background: #f7f8fa;
  border-radius: 12px 12px 0 0;
  overflow: hidden;
  position: relative;
  padding-bottom: var(--keyboard-offset);
}

// ==================== Header ====================

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  background: #fff;
  border-bottom: 1px solid #eee;

  .header-info {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .history-btn {
    color: #16a085;
    padding: 13px;
    margin: -13px;
  }

  .ai-avatar {
    font-size: 22px;
  }

  .header-titles {
    display: flex;
    flex-direction: column;
    line-height: 1.2;
  }

  .ai-name {
    font-size: 15px;
    font-weight: 600;
    color: #333;
  }

  .session-title {
    font-size: 11px;
    color: #7b8a8b;
    max-width: 170px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .close-btn {
    padding: 13px;
    margin: -13px;
    cursor: pointer;
  }
}

// ==================== Body ====================

.panel-body {
  flex: 1;
  overflow-y: auto;
  padding: 12px 12px 4px;
  -webkit-overflow-scrolling: touch;
}

// ==================== P2: 骨架屏 ====================

.skeleton-wrap {
  padding: 8px 0;
}

.skeleton-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 18px;

  &.sk-right {
    flex-direction: row-reverse;
  }
}

.skeleton-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: #e8e8e8;
  flex-shrink: 0;
  animation: skeleton-shimmer 1.5s infinite ease-in-out;
}

.skeleton-lines {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 4px;
}

.skeleton-line {
  height: 14px;
  border-radius: 7px;
  background: #e8e8e8;
  animation: skeleton-shimmer 1.5s infinite ease-in-out;

  &:nth-child(2) {
    animation-delay: 0.15s;
  }
}

@keyframes skeleton-shimmer {
  0%, 100% { opacity: 0.4; }
  50% { opacity: 1; }
}

// ==================== P2: 欢迎页 ====================

.welcome-bubble {
  .welcome-header {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 6px;
  }

  .welcome-wave {
    font-size: 20px;
    animation: wave-hand 2s ease-in-out infinite;
    transform-origin: 70% 70%;
    display: inline-block;
  }

  .welcome-title {
    font-size: 16px;
    font-weight: 700;
    color: #1f2d3d;
  }

  .welcome-desc {
    font-size: 13px;
    color: #666;
    margin-bottom: 12px;
  }
}

@keyframes wave-hand {
  0%, 100% { transform: rotate(0deg); }
  15% { transform: rotate(14deg); }
  30% { transform: rotate(-8deg); }
  45% { transform: rotate(14deg); }
  60% { transform: rotate(-4deg); }
  75% { transform: rotate(10deg); }
  85% { transform: rotate(0deg); }
}

.quick-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.quick-tag {
  display: inline-flex;
  align-items: center;
  padding: 8px 14px;
  min-height: 44px;
  font-size: 12px;
  color: #16a085;
  background: #e8f8f5;
  border-radius: 14px;
  cursor: pointer;
  transition: background 0.2s;
  box-sizing: border-box;

  &:active {
    background: #d0f0ea;
  }
}

// ==================== P2: 时间分割线 ====================

.time-divider {
  text-align: center;
  padding: 8px 0;
  font-size: 11px;
  color: #8c8c8c;
}

// ==================== 消息气泡 ====================

.msg-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 12px;
  gap: 8px;

  &.user {
    flex-direction: row-reverse;
  }
}

.msg-avatar {
  flex-shrink: 0;
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  border-radius: 50%;
  background: #fff;
}

.msg-bubble {
  max-width: 78%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
}

.ai-bubble {
  background: #fff;
  color: #333;
  border-top-left-radius: 4px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.08);

  :deep(p) {
    margin: 0 0 8px;
    &:last-child { margin-bottom: 0; }
  }

  :deep(h1) {
    font-size: 17px;
    font-weight: 700;
    margin: 12px 0 6px;
    padding-bottom: 4px;
    border-bottom: 2px solid #16a085;
    color: #222;
  }

  :deep(h2) {
    font-size: 16px;
    font-weight: 700;
    margin: 10px 0 5px;
    padding-bottom: 3px;
    border-bottom: 1px solid #e5e5e5;
    color: #222;
  }

  :deep(h3) {
    font-size: 15px;
    font-weight: 600;
    margin: 8px 0 4px;
    color: #333;
  }

  :deep(h4), :deep(h5), :deep(h6) {
    font-size: 14px;
    font-weight: 600;
    margin: 6px 0 3px;
    color: #444;
  }

  :deep(strong) {
    font-weight: 700;
    color: #1a1a1a;
  }

  :deep(em) {
    font-style: italic;
    color: #555;
  }

  :deep(ul), :deep(ol) {
    margin: 4px 0 8px;
    padding-left: 20px;
  }

  :deep(li) {
    margin-bottom: 3px;
    line-height: 1.5;

    &::marker {
      color: #16a085;
    }
  }

  :deep(code) {
    background: #e8f8f5;
    color: #16a085;
    padding: 2px 6px;
    border-radius: 4px;
    font-size: 12px;
    font-family: 'Menlo', 'Monaco', 'Consolas', monospace;
  }

  :deep(pre) {
    background: #1e1e2e;
    color: #cdd6f4;
    padding: 12px 14px;
    border-radius: 8px;
    overflow-x: auto;
    margin: 8px 0;
    font-size: 12px;
    line-height: 1.5;
    -webkit-overflow-scrolling: touch;
    border: 1px solid #313244;

    code {
      background: none;
      padding: 0;
      color: inherit;
      font-size: inherit;
    }
  }

  :deep(blockquote) {
    margin: 8px 0;
    padding: 8px 14px;
    border-left: 3px solid #16a085;
    color: #555;
    background: linear-gradient(135deg, #f0faf8, #f7f8fa);
    border-radius: 0 6px 6px 0;
    font-size: 13px;

    p {
      margin: 0;
    }
  }

  :deep(.table-wrapper),
  :deep(table) {
    display: block;
    overflow-x: auto;
    -webkit-overflow-scrolling: touch;
    margin: 8px 0;
  }

  :deep(table) {
    border-collapse: separate;
    border-spacing: 0;
    width: 100%;
    min-width: 280px;
    font-size: 12px;
    border: 1px solid #e0e0e0;
    border-radius: 8px;
    overflow: hidden;
  }

  :deep(thead) {
    background: linear-gradient(135deg, #16a085, #1abc9c);
  }

  :deep(th) {
    padding: 8px 10px;
    text-align: left;
    font-weight: 600;
    color: #fff;
    font-size: 12px;
    white-space: nowrap;
    border-bottom: none;
  }

  :deep(td) {
    padding: 7px 10px;
    text-align: left;
    color: #444;
    border-bottom: 1px solid #f0f0f0;
  }

  :deep(tbody tr:nth-child(even)) {
    background: #f9fafb;
  }

  :deep(tbody tr:last-child td) {
    border-bottom: none;
  }

  :deep(tbody tr:hover) {
    background: #e8f8f5;
  }

  :deep(hr) {
    border: none;
    height: 1px;
    background: linear-gradient(to right, transparent, #d5d5d5, transparent);
    margin: 10px 0;
  }

  :deep(a) {
    color: #16a085;
    text-decoration: none;
    border-bottom: 1px dashed #16a085;
    transition: color 0.2s;

    &:active {
      color: #0e7c62;
    }
  }

  :deep(del) {
    color: #999;
    text-decoration: line-through;
  }

  :deep(img) {
    max-width: 100%;
    border-radius: 6px;
    margin: 4px 0;
  }
}

// ==================== P1: 消息操作按钮 ====================

.msg-actions {
  display: flex;
  gap: 12px;
  margin-top: 8px;
  padding-top: 6px;
  border-top: 1px solid #f0f0f0;
}

.msg-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  border: none;
  background: transparent;
  color: #666;
  font-size: 11px;
  padding: 6px 4px;
  min-height: 44px;
  transition: color 0.2s;

  &:active {
    color: #16a085;
  }
}

// ==================== 打字光标 ====================

.typing-cursor {
  display: inline-block;
  color: #16a085;
  font-weight: 300;
  animation: cursor-blink 0.8s infinite;
  margin-left: 1px;
  vertical-align: baseline;
}

@keyframes cursor-blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

.user-bubble {
  background: linear-gradient(135deg, #16a085, #1abc9c);
  color: #fff;
  border-top-right-radius: 4px;
  white-space: pre-wrap;
}

// ==================== 思考动画 ====================

.thinking-bubble {
  background: #fff;
}

.thinking-indicator {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 2px 0;
}

.thinking-icon {
  font-size: 16px;
  animation: thinking-sparkle 2s infinite ease-in-out;
}

@keyframes thinking-sparkle {
  0%, 100% { transform: scale(1) rotate(0deg); opacity: 0.8; }
  50% { transform: scale(1.2) rotate(15deg); opacity: 1; }
}

.thinking-text {
  font-size: 13px;
  color: #888;
  font-weight: 500;
}

.thinking-dots {
  display: flex;
  align-items: center;
  gap: 3px;

  .dot {
    width: 4px;
    height: 4px;
    border-radius: 50%;
    background: #16a085;
    animation: thinking-bounce 1.4s infinite ease-in-out;

    &:nth-child(2) { animation-delay: 0.2s; }
    &:nth-child(3) { animation-delay: 0.4s; }
  }
}

@keyframes thinking-bounce {
  0%, 80%, 100% { transform: scale(0.6); opacity: 0.3; }
  40% { transform: scale(1); opacity: 1; }
}

// ==================== P1: 回到底部按钮 ====================

.scroll-bottom-btn {
  position: absolute;
  right: 16px;
  bottom: 70px;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  z-index: 10;
  color: #666;

  &:active {
    background: #f5f5f5;
  }
}

.scroll-btn-enter-active,
.scroll-btn-leave-active {
  transition: all 0.2s ease;
}

.scroll-btn-enter-from,
.scroll-btn-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

// ==================== Footer ====================

.panel-footer {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  background: #fff;
  border-top: 1px solid #eee;
  padding-bottom: calc(10px + env(safe-area-inset-bottom));
}

.chat-input {
  flex: 1;
  min-height: 36px;
  max-height: 100px;
  padding: 8px 12px;
  font-size: 14px;
  border: 1px solid #e5e5e5;
  border-radius: 18px;
  outline: none;
  background: #f7f8fa;
  transition: border-color 0.2s;
  resize: none;
  overflow-y: auto;
  line-height: 1.4;
  font-family: inherit;

  &:focus {
    border-color: #16a085;
  }

  &::placeholder {
    color: #999;
  }
}

.send-btn {
  flex-shrink: 0;
  border-radius: 18px;
  padding: 0 16px;
  height: 36px;
  background: linear-gradient(135deg, #16a085, #1abc9c);
  border-color: #16a085;
  align-self: flex-end;

  &:disabled, &[disabled] {
    background: #e8e8e8 !important;
    border-color: #e8e8e8 !important;
    color: #bbb !important;
  }
}

// ==================== 会话面板 ====================

.session-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #fff;
}

.session-panel-header {
  height: 52px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 14px;
  border-bottom: 1px solid #f0f0f0;
}

.session-panel-title {
  font-size: 15px;
  font-weight: 600;
  color: #223;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}

.session-item {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  padding: 10px;
  border-radius: 8px;
  border: 1px solid transparent;
  background: #f8fafa;

  &.active {
    border-color: #b6e8de;
    background: #ecf9f6;
  }
}

.session-swipe-item {
  margin-bottom: 8px;
}

.swipe-action-btn {
  height: 100%;
}

.session-main {
  flex: 1;
  min-width: 0;
}

.session-item-title {
  font-size: 13px;
  color: #213547;
  font-weight: 600;
  margin-bottom: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-item-preview {
  font-size: 12px;
  color: #6b7280;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-item-time {
  font-size: 11px;
  color: #9aa1a9;
  margin-top: 4px;
}

.session-empty {
  padding: 40px 0;
  text-align: center;
  font-size: 13px;
  color: #9aa1a9;
}
</style>
