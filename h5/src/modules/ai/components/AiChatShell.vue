<script setup lang="ts">
/**
 * AI 对话模块 - 主面板骨架
 */

import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { useAiChatStore } from '../stores/useAiChatStore'
import { useAiScroll, useViewportKeyboard } from '../composables'
import AiChatHeader from './AiChatHeader.vue'
import AiMessageList from './AiMessageList.vue'
import AiComposer from './AiComposer.vue'
import AiSessionDrawer from './AiSessionDrawer.vue'
import AiScrollToBottom from './AiScrollToBottom.vue'

// 引入主题样式
import '../styles/theme.scss'

// Props
defineProps<{
  /** 是否启用暗色模式 */
  dark?: boolean
}>()

// Emits
const emit = defineEmits<{
  close: []
}>()

// Store
const store = useAiChatStore()

// 滚动控制
const {
  scrollRef,
  isNearBottom,
  showScrollButton,
  scrollToBottom,
  onScroll
} = useAiScroll({ threshold: 80 })

type AiMessageListExpose = {
  getScrollElement: () => HTMLElement | null
}

const messageListRef = ref<AiMessageListExpose | null>(null)

watch(
  messageListRef,
  (instance) => {
    scrollRef.value = instance?.getScrollElement() ?? null
    if (scrollRef.value) {
      onScroll()
    }
  },
  { immediate: true }
)

// 键盘适配
const { isKeyboardVisible } = useViewportKeyboard()

// 会话抽屉
const sessionDrawerVisible = ref(false)

// 是否显示欢迎页
const showWelcome = computed(() => {
  return store.activeMessages.length === 0 && !store.isBusy
})

// 当前流式消息的渲染进度签名
const streamingProgressKey = computed(() => {
  const currentMessageId = store.streamState.messageId
  if (!store.isStreaming || !currentMessageId) return ''

  const message = store.activeMessages.find(item => item.id === currentMessageId)
  if (!message) return ''

  const partsKey = message.parts.map((part) => {
    switch (part.type) {
      case 'markdown_text':
        return `${part.id}:${part.status}:${part.rawText.length}:${part.html.length}`
      case 'house_card':
        return `${part.id}:${part.status}:${String(part.data.houseId ?? '')}:${String(part.data.title ?? '')}`
      case 'action_buttons':
        return `${part.id}:${part.status}:${part.data.buttons.length}`
      case 'citation_list':
        return `${part.id}:${part.status}:${part.data.items.length}`
      case 'error_notice':
        return `${part.id}:${part.status}:${part.data.message?.length || 0}`
      default:
        return `${part.id}:${part.status}`
    }
  }).join('|')

  return `${message.id}:${message.status}:${message.parts.length}:${partsKey}`
})

// 监听消息变化，自动滚动
watch(
  () => store.activeMessages.length,
  (newLen, oldLen) => {
    if (newLen > (oldLen || 0)) {
      setTimeout(() => scrollToBottom(true), 50)
    }
  }
)

// 监听流式状态
watch(
  () => store.isStreaming,
  (streaming) => {
    if (streaming) {
      scrollToBottom(true)
    }
  }
)

// 流式内容增长时，若用户仍停留在底部附近，则自动追踪到底部
watch(
  streamingProgressKey,
  (progress, prevProgress) => {
    if (!progress || progress === prevProgress) return
    if (!isNearBottom.value) return
    nextTick(() => scrollToBottom())
  },
  { flush: 'post' }
)

// 键盘弹起时滚动到底部
watch(isKeyboardVisible, (visible) => {
  if (visible) {
    setTimeout(() => scrollToBottom(true), 300)
  }
})

// 打开会话抽屉
function openSessionDrawer() {
  sessionDrawerVisible.value = true
}

// 关闭会话抽屉
function closeSessionDrawer() {
  sessionDrawerVisible.value = false
}

// 切换会话
async function handleSwitchSession(sessionId: string) {
  try {
    await store.switchSession(sessionId)
    closeSessionDrawer()
    setTimeout(() => scrollToBottom(true), 100)
  } catch (e) {
    console.error('Failed to switch session:', e)
  }
}

// 新建会话
async function handleCreateSession() {
  try {
    await store.createNewSession()
    closeSessionDrawer()
  } catch (e) {
    console.error('Failed to create session:', e)
  }
}

// 发送消息
async function handleSend(question: string) {
  await store.sendQuestion(question)
}

// 发送快捷问题
async function handleQuickSend(text: string) {
  await store.sendQuestion(text)
}

// 重新生成
async function handleRegenerate(messageId: string) {
  await store.regenerate(messageId)
}

// 回到底部
function handleScrollToBottom() {
  scrollToBottom(true)
}

// 生命周期
onMounted(async () => {
  try {
    await store.bootstrap()
    if (!store.activeSessionId) {
      await store.ensureSession()
    }
    if (store.activeSessionId) {
      await store.fetchRecentHistory(store.activeSessionId, 50)
    }
  } catch (e) {
    console.error('Failed to initialize AI chat:', e)
  }
})

onBeforeUnmount(() => {
  if (store.streamState.abortController) {
    store.cancelStreaming()
  }
})
</script>

<template>
  <div :class="['ai-chat-shell', { dark }]">
    <AiChatHeader
      :title="store.currentSessionTitle"
      :is-busy="store.isBusy"
      :phase="store.streamState.phase"
      @open-history="openSessionDrawer"
      @close="emit('close')"
    />

    <AiMessageList
      ref="messageListRef"
      :messages="store.activeMessages"
      :loading="store.streamState.phase === 'history_loading'"
      :streaming="store.isStreaming"
      :streaming-message-id="store.streamState.messageId"
      :show-welcome="showWelcome"
      @scroll="onScroll"
      @regenerate="handleRegenerate"
      @quick-send="handleQuickSend"
    />

    <div v-if="!showWelcome" class="ai-footer-disclaimer">
      咨询内容仅供参考，具体以实际房源和合同为准
    </div>

    <AiScrollToBottom
      :visible="showScrollButton"
      @click="handleScrollToBottom"
    />

    <AiComposer
      :disabled="!store.canSend"
      :loading="store.isBusy"
      @send="handleSend"
    />

    <AiSessionDrawer
      v-model:visible="sessionDrawerVisible"
      :sessions="Object.values(store.sessionMap)"
      :active-session-id="store.activeSessionId"
      :order="store.sessionOrderList"
      :phase="store.streamState.phase"
      @switch="handleSwitchSession"
      @create="handleCreateSession"
      @rename="store.renameSession"
      @delete="store.deleteSessionById"
    />
  </div>
</template>

<style scoped lang="scss">
.ai-chat-shell {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  position: relative;
  overflow: hidden;
}

.ai-footer-disclaimer {
  padding: 10px 18px 0;
  font-size: 11px;
  line-height: 1.5;
  color: var(--ai-text-tertiary);
  text-align: center;
  flex-shrink: 0;
}
</style>
