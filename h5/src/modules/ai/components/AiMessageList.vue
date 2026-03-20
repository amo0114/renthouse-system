<script setup lang="ts">
/**
 * AI 对话模块 - 消息列表组件
 *
 * 支持虚拟滚动，优化长对话性能
 */

import { ref, computed, watch, type PropType } from 'vue'
import { useVirtualizer } from '@tanstack/vue-virtual'
import type { AiMessageWithParts } from '../domain/types'
import AiMessageItem from './AiMessageItem.vue'
import AiWelcomeScreen from './AiWelcomeScreen.vue'

const props = defineProps({
  messages: {
    type: Array as PropType<AiMessageWithParts[]>,
    required: true
  },
  loading: {
    type: Boolean,
    default: false
  },
  streaming: {
    type: Boolean,
    default: false
  },
  streamingMessageId: {
    type: String,
    default: null
  },
  showWelcome: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits<{
  scroll: []
  regenerate: [messageId: string]
  'quick-send': [text: string]
}>()

// 滚动容器引用
const scrollRef = ref<HTMLElement | null>(null)

// 骨架屏项目数
const skeletonCount = 4

// 快捷问题列表
const quickQuestions = [
  { id: 'q1', text: '帮我找朝阳区两室一厅5000以内的房子', label: '找房推荐' },
  { id: 'q2', text: '押一付三是什么意思？', label: '租房问答' },
  { id: 'q3', text: '怎么预约看房？', label: '预约指引' },
  { id: 'q4', text: '租房签合同要注意什么？', label: '合同须知' },
  { id: 'q5', text: '杭州有哪些便宜的房源？', label: '城市找房' },
  { id: 'q6', text: '报修流程是怎样的？', label: '报修指南' }
]

// 虚拟列表配置 - 只在消息数量超过阈值时启用
const VIRTUAL_THRESHOLD = 50
const ESTIMATED_ITEM_HEIGHT = 100

const enableVirtualization = computed(() => props.messages.length > VIRTUAL_THRESHOLD)

// 虚拟滚动实例
const virtualizer = useVirtualizer(
  computed(() => ({
    count: props.messages.length,
    getScrollElement: () => scrollRef.value,
    estimateSize: () => ESTIMATED_ITEM_HEIGHT,
    overscan: 5
  }))
)

// 虚拟列表项
const virtualItems = computed(() => virtualizer.value.getVirtualItems())

// 发送快捷问题
function sendQuick(text: string) {
  emit('quick-send', text)
}

// 滚动事件处理
function handleScroll() {
  emit('scroll')
  // 虚拟列表需要手动触发更新
  if (enableVirtualization.value) {
    virtualizer.value.measure()
  }
}

// 格式化时间
function formatTime(ts: number): string {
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

// 判断是否显示时间分割线
function shouldShowTimeDivider(msg: AiMessageWithParts, index: number): boolean {
  if (!msg.ts) return false
  if (index === 0) return true
  const prev = props.messages[index - 1]
  if (!prev?.ts) return false
  // 相隔超过 5 分钟显示分割线
  return msg.ts - prev.ts > 5 * 60 * 1000
}

// 滚动到底部
function scrollToBottom(smooth = true) {
  if (!scrollRef.value) return

  if (enableVirtualization.value) {
    // 虚拟列表：滚动到最后一项
    virtualizer.value.scrollToIndex(props.messages.length - 1, { align: 'end' })
  } else {
    scrollRef.value.scrollTo({
      top: scrollRef.value.scrollHeight,
      behavior: smooth ? 'smooth' : 'auto'
    })
  }
}

// 监听消息变化，自动滚动到底部
watch(
  () => props.messages.length,
  (newLen, oldLen) => {
    if (newLen > (oldLen || 0)) {
      // 延迟一帧确保 DOM 更新
      requestAnimationFrame(() => {
        scrollToBottom(false)
      })
    }
  }
)

// 暴露滚动容器访问器，供父组件绑定滚动控制
defineExpose({
  getScrollElement: () => scrollRef.value,
  scrollToBottom
})
</script>

<template>
  <div
    ref="scrollRef"
    class="ai-message-list"
    role="log"
    aria-label="对话消息列表"
    aria-live="polite"
    @scroll="handleScroll"
  >
    <!-- 骨架屏 -->
    <div v-if="loading" class="skeleton-wrap">
      <div
        v-for="i in skeletonCount"
        :key="i"
        :class="['skeleton-item', i % 2 === 0 ? 'sk-right' : 'sk-left']"
      >
        <div class="skeleton-avatar"></div>
        <div class="skeleton-lines">
          <div class="skeleton-line" :style="{ width: (45 + i * 12) + '%' }"></div>
          <div class="skeleton-line" :style="{ width: (30 + i * 8) + '%' }"></div>
        </div>
      </div>
    </div>

    <!-- 欢迎页 -->
    <AiWelcomeScreen
      v-else-if="showWelcome"
      :questions="quickQuestions"
      @select="sendQuick"
    />

    <!-- 虚拟列表模式 -->
    <div
      v-else-if="enableVirtualization"
      class="virtual-list-container"
      :style="{ height: virtualizer.getTotalSize() + 'px' }"
    >
      <div
        v-for="virtualItem in virtualItems"
        :key="virtualItem.key"
        class="virtual-item"
        :style="{
          position: 'absolute',
          top: 0,
          left: 0,
          width: '100%',
          transform: `translateY(${virtualItem.start}px)`
        }"
        :data-index="virtualItem.index"
      >
        <!-- 时间分割线 -->
        <div
          v-if="shouldShowTimeDivider(messages[virtualItem.index], virtualItem.index)"
          class="time-divider"
        >
          {{ formatTime(messages[virtualItem.index].ts) }}
        </div>

        <!-- 消息项 -->
        <AiMessageItem
          :message="messages[virtualItem.index]"
          :is-streaming="streaming && messages[virtualItem.index].id === streamingMessageId"
          @regenerate="emit('regenerate', $event)"
        />
      </div>
    </div>

    <!-- 普通列表模式 -->
    <template v-else>
      <template v-for="(msg, idx) in messages" :key="msg.id">
        <!-- 时间分割线 -->
        <div v-if="shouldShowTimeDivider(msg, idx)" class="time-divider">
          {{ formatTime(msg.ts) }}
        </div>

        <!-- 消息项 -->
        <AiMessageItem
          :message="msg"
          :is-streaming="streaming && msg.id === streamingMessageId"
          @regenerate="emit('regenerate', $event)"
        />
      </template>
    </template>

    <!-- 思考中动画 -->
    <div v-if="streaming && !streamingMessageId" class="msg-item ai">
      <div class="msg-avatar ai-avatar">
        <svg viewBox="0 0 32 32" class="avatar-svg">
          <circle cx="16" cy="16" r="15" fill="#e8f5e9"/>
          <path d="M10 16 L16 11 L22 16" stroke="#16a085" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/>
          <rect x="12" y="16" width="8" height="6" rx="0.5" fill="#16a085"/>
          <rect x="15" y="18" width="2" height="4" rx="0.25" fill="#fff"/>
        </svg>
      </div>
      <div class="msg-bubble ai thinking-bubble">
        <div class="ai-thinking">
          <span class="ai-thinking-text">正在思考</span>
          <span class="ai-thinking-dots">
            <span class="dot"></span>
            <span class="dot"></span>
            <span class="dot"></span>
          </span>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.ai-message-list {
  flex: 1;
  overflow-y: auto;
  padding: 12px 12px 4px;
  -webkit-overflow-scrolling: touch;
  scroll-behavior: smooth;
  position: relative;
}

.virtual-list-container {
  position: relative;
  width: 100%;
}

.virtual-item {
  will-change: transform;
}

// 骨架屏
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
  background: var(--ai-border);
  flex-shrink: 0;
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
  background: var(--ai-border);
  animation: skeleton-shimmer 1.5s infinite ease-in-out;

  &:nth-child(2) {
    animation-delay: 0.15s;
  }
}

@keyframes skeleton-shimmer {
  0%, 100% { opacity: 0.4; }
  50% { opacity: 1; }
}

// 暗色模式骨架屏
.dark .skeleton-avatar,
.dark .skeleton-line {
  background: var(--ai-border);
}

// 时间分割线
.time-divider {
  text-align: center;
  padding: 8px 0;
  font-size: 11px;
  color: var(--ai-text-tertiary);
}

// 消息项（思考状态）
.msg-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 16px;
  gap: 10px;

  &.ai {
    flex-direction: row;
  }

  &.user {
    flex-direction: row-reverse;
  }
}

.msg-avatar {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  overflow: hidden;

  &.ai-avatar {
    background: var(--ai-primary-light);
  }
}

.avatar-svg {
  width: 100%;
  height: 100%;
}

.msg-bubble {
  max-width: 80%;
  padding: 12px 16px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;

  &.ai {
    background: var(--ai-surface);
    color: var(--ai-text);
    border-top-left-radius: 4px;
    box-shadow: 0 1px 3px var(--ai-shadow);
  }

  &.user {
    background: var(--ai-user-bubble);
    color: #fff;
    border-top-right-radius: 4px;
    white-space: pre-wrap;
  }
}

.thinking-bubble {
  background: var(--ai-surface);
}
</style>
