<script setup lang="ts">
/**
 * AI 对话模块 - 主面板骨架
 *
 * 组合所有子组件，提供完整的对话界面
 */

import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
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
const { keyboardHeight, isKeyboardVisible } = useViewportKeyboard()

// 会话抽屉
const sessionDrawerVisible = ref(false)

// 是否显示欢迎页
const showWelcome = computed(() => {
  return store.activeMessages.length === 0 && !store.isBusy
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
      // 流式开始时滚动到底部
      scrollToBottom(true)
    }
  }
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
  // 清理流状态
  if (store.isStreaming) {
    store.cancelStreaming()
  }
})
</script>

<template>
  <div :class="['ai-chat-shell', { dark }]">
    <!-- Header -->
    <AiChatHeader
      :title="store.currentSessionTitle"
      :is-busy="store.isBusy"
      @open-history="openSessionDrawer"
      @close="emit('close')"
    />

    <!-- Message List -->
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

    <!-- Scroll to Bottom Button -->
    <AiScrollToBottom
      :visible="showScrollButton"
      :style="{ bottom: 'calc(70px + env(safe-area-inset-bottom))' }"
      @click="handleScrollToBottom"
    />

    <!-- Composer -->
    <AiComposer
      :disabled="!store.canSend"
      :loading="store.isBusy"
      @send="handleSend"
    />

    <!-- Session Drawer -->
    <AiSessionDrawer
      v-model:visible="sessionDrawerVisible"
      :sessions="Object.values(store.sessionMap)"
      :active-session-id="store.activeSessionId"
      :order="store.sessionOrderList"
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
  background: linear-gradient(180deg, var(--ai-bg) 0%, #f0f4f8 100%);
  position: relative;
  overflow: hidden;
}

// 暗色模式渐变
.dark.ai-chat-shell {
  background: linear-gradient(180deg, var(--ai-bg) 0%, #0d1117 100%);
}
</style>
