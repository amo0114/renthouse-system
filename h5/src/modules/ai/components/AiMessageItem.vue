<script setup lang="ts">
/**
 * AI 对话模块 - 单条消息组件
 */

import { computed, onBeforeUnmount, ref, watch, type PropType } from 'vue'
import type { AiMessage, Segment } from '../domain/types'
import AiBrandIcon from './AiBrandIcon.vue'
import MarkdownPart from './renderers/MarkdownPart.vue'
import HouseCardPart from './renderers/HouseCardPart.vue'
import ErrorSegment from './renderers/ErrorSegment.vue'

const props = defineProps({
  message: {
    type: Object as PropType<AiMessage>,
    required: true
  },
  isStreaming: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits<{
  regenerate: [messageId: string]
}>()

const waitingPrompts = [
  '先帮你梳理需求，再给出更贴近的建议。',
  '正在看位置、预算和房型这些条件。',
  '我会尽量把建议说得直接一点，方便你继续问。',
  '稍等一下，我在把回复整理得更清楚自然。'
]

type CardSegment = Extract<Segment, { kind: 'card' }>
type SegmentGroup =
  | { kind: 'carousel'; segments: CardSegment[] }
  | { kind: 'single'; segments: [Segment] }

/** 把连续的 card segments 分组成横滑 carousel */
const groupedSegments = computed<SegmentGroup[]>(() => {
  const segments = props.message.segments || []
  const groups: SegmentGroup[] = []
  let carousel: CardSegment[] = []

  for (const seg of segments) {
    if (seg.kind === 'card') {
      carousel.push(seg)
      continue
    }
    if (carousel.length > 0) {
      groups.push({ kind: 'carousel', segments: carousel })
      carousel = []
    }
    groups.push({ kind: 'single', segments: [seg] })
  }
  if (carousel.length > 0) {
    groups.push({ kind: 'carousel', segments: carousel })
  }
  return groups
})

const hasVisibleContent = computed(() => {
  return props.message.segments?.some((seg) => {
    if (seg.kind === 'text') return Boolean(seg.content?.trim())
    return true
  }) || false
})

const showActions = computed(() => {
  return props.message.role === 'ai'
      && props.message.status === 'done'
      && !props.isStreaming
})

const showPendingReply = computed(() => {
  return props.message.role === 'ai'
      && props.message.status === 'streaming'
      && !hasVisibleContent.value
})

const showStreamingHint = computed(() => {
  return props.message.role === 'ai'
      && props.message.status === 'streaming'
      && hasVisibleContent.value
})

const streamingLabel = computed(() => {
  return hasVisibleContent.value ? '继续补充细节中' : '正在整理回复'
})

const waitingPromptIndex = ref(0)
const isWarmupStage = ref(true)
let waitingPromptTimer: ReturnType<typeof setInterval> | null = null
let waitingWarmupTimer: ReturnType<typeof setTimeout> | null = null

function clearWaitingTimers() {
  if (waitingPromptTimer) { clearInterval(waitingPromptTimer); waitingPromptTimer = null }
  if (waitingWarmupTimer) { clearTimeout(waitingWarmupTimer); waitingWarmupTimer = null }
}

const activeWaitingPrompt = computed(() => waitingPrompts[waitingPromptIndex.value] || waitingPrompts[0])

watch(showPendingReply, (waiting) => {
  clearWaitingTimers()
  if (!waiting) {
    isWarmupStage.value = true
    waitingPromptIndex.value = 0
    return
  }
  isWarmupStage.value = true
  waitingPromptIndex.value = 0
  waitingWarmupTimer = setTimeout(() => { isWarmupStage.value = false }, 900)
  waitingPromptTimer = setInterval(() => {
    waitingPromptIndex.value = (waitingPromptIndex.value + 1) % waitingPrompts.length
  }, 2400)
}, { immediate: true })

onBeforeUnmount(() => clearWaitingTimers())

async function copyMessage() {
  // 仅拼接 text segments
  const text = props.message.segments
      .filter((s): s is Extract<Segment, { kind: 'text' }> => s.kind === 'text')
      .map(s => s.content)
      .join('\n')
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.cssText = 'position:fixed;opacity:0'
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
  }
}

function handleRegenerate() {
  emit('regenerate', props.message.id)
}
</script>

<template>
  <div :class="['ai-message-item', message.role, { 'is-streaming': isStreaming }]">
    <div class="message-avatar">
      <div v-if="message.role === 'ai'" class="avatar-chip ai-avatar">
        <AiBrandIcon />
      </div>
      <div v-else class="avatar-chip user-avatar">我</div>
    </div>

    <div class="message-main">
      <div v-if="message.role === 'ai'" class="message-content-wrapper">
        <!-- streaming 等待气泡 -->
        <div v-if="showPendingReply" class="message-bubble ai-bubble waiting-bubble">
          <div class="waiting-badge-row">
            <span class="waiting-badge">小寓管家</span>
            <span class="waiting-status">{{ isWarmupStage ? '已收到需求' : '整理回复中' }}</span>
          </div>
          <div class="waiting-copy">
            <transition name="fade-fast" mode="out-in">
              <p :key="activeWaitingPrompt" class="waiting-text">{{ activeWaitingPrompt }}</p>
            </transition>
            <div class="waiting-dots" aria-hidden="true">
              <span></span><span></span><span></span>
            </div>
          </div>
          <div class="waiting-lines">
            <span class="waiting-line ai-skeleton waiting-line-strong"></span>
            <span class="waiting-line ai-skeleton"></span>
            <span v-if="!isWarmupStage" class="waiting-line ai-skeleton waiting-line-soft"></span>
          </div>
        </div>

        <!-- segments 时间线渲染 -->
        <template v-else>
          <template v-for="(group, gi) in groupedSegments" :key="gi">
            <div v-if="group.kind === 'carousel'" class="house-carousel">
              <div class="carousel-track">
                <HouseCardPart
                    v-for="(s, i) in group.segments"
                    :key="i"
                    :segment="s"
                    class="carousel-card"
                />
              </div>
            </div>
            <template v-else>
              <div v-if="group.segments[0].kind === 'text'" class="message-bubble ai-bubble">
                <MarkdownPart :segment="group.segments[0]" />
              </div>
              <ErrorSegment
                  v-else-if="group.segments[0].kind === 'error'"
                  :segment="group.segments[0]"
              />
            </template>
          </template>

          <!-- message 级 actions：始终在所有 segment 之后 -->
          <div v-if="showActions" class="message-actions">
            <button type="button" class="message-action-btn" @click="copyMessage">复制</button>
            <button type="button" class="message-action-btn" @click="handleRegenerate">重新生成</button>
          </div>
        </template>

        <div v-if="showStreamingHint" class="streaming-hint">
          <span class="streaming-wave" aria-hidden="true">
            <span></span><span></span><span></span>
          </span>
          <span>{{ streamingLabel }}</span>
        </div>
      </div>

      <div v-else class="message-bubble user-bubble">
        {{ message.content }}
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.ai-message-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 18px;

  &.user {
    flex-direction: row-reverse;
  }
}

.message-avatar {
  flex-shrink: 0;
}

.avatar-chip {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  font-size: 11px;
  font-weight: 600;

  &.ai-avatar {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
    border: none;

    :deep(svg) {
      width: 18px;
      height: 18px;
    }
  }

  &.user-avatar {
    background: #e9ecef;
    color: #495057;
    border: none;
  }
}

.message-main {
  max-width: min(90%, 720px);
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;

  .user & {
    align-items: flex-end;
  }
}

.message-content-wrapper {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.message-bubble {
  width: fit-content;
  max-width: 100%;
  border-radius: 18px;
  line-height: 1.6;
  animation: bubble-rise 0.34s var(--ai-easing);
}

.ai-bubble {
  padding: 14px 16px;
  background: var(--ai-ai-bubble-bg);
  border: 1px solid var(--ai-ai-bubble-border);
  box-shadow: var(--ai-shadow-sm);
  border-radius: 18px 18px 18px 8px;
  backdrop-filter: blur(10px);
}

.user-bubble {
  max-width: 100%;
  padding: 10px 16px;
  background: var(--ai-user-bubble);
  color: #fff;
  white-space: pre-wrap;
  box-shadow: 0 4px 14px rgba(31, 91, 73, 0.12);
  border-radius: 16px 4px 16px 16px;
}

.house-carousel {
  margin: 4px -4px 0;
}

.carousel-track {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding: 4px;
  scroll-snap-type: x proximity;
  -webkit-overflow-scrolling: touch;

  &::-webkit-scrollbar {
    display: none;
  }
}

.carousel-card {
  flex: 0 0 clamp(248px, 72vw, 304px);
  scroll-snap-align: start;

  :deep(.concierge-property-showcase) {
    margin: 0;
    height: 100%;
  }
}

.streaming-hint {
  margin-top: 2px;
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 6px 10px;
  width: fit-content;
  border-radius: 999px;
  background: rgba(255, 253, 250, 0.72);
  border: 1px solid rgba(31, 91, 73, 0.08);
  font-size: 12px;
  color: var(--ai-text-secondary);
  font-weight: 500;
}

.streaming-wave {
  display: inline-flex;
  align-items: flex-end;
  gap: 3px;
  height: 12px;

  span {
    width: 3px;
    border-radius: 999px;
    background: var(--ai-primary);
    animation: streaming-wave 1.15s infinite ease-in-out;

    &:nth-child(1) {
      height: 6px;
      animation-delay: 0s;
    }

    &:nth-child(2) {
      height: 10px;
      animation-delay: 0.12s;
    }

    &:nth-child(3) {
      height: 7px;
      animation-delay: 0.24s;
    }
  }
}

.message-actions {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--ai-border-subtle);
  display: flex;
  gap: 8px;
}

.message-action-btn {
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid var(--ai-border-subtle);
  background: rgba(255, 255, 255, 0.6);
  color: var(--ai-text-muted);
  font-size: 11px;
  font-weight: 500;
  transition: all 0.2s var(--ai-easing);

  &:active {
    background: var(--ai-primary-light);
    border-color: transparent;
    color: var(--ai-primary);
  }
}

.waiting-bubble {
  min-width: min(280px, 100%);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.waiting-badge-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.waiting-badge {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  background: rgba(31, 91, 73, 0.08);
  color: var(--ai-primary);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.03em;
}

.waiting-status {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  letter-spacing: 0.02em;
}

.waiting-copy {
  display: flex;
  align-items: center;
  gap: 12px;
  justify-content: space-between;
}

.waiting-text {
  margin: 0;
  color: var(--ai-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.waiting-dots {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;

  span {
    width: 5px;
    height: 5px;
    border-radius: 50%;
    background: var(--ai-primary);
    animation: waiting-dot-bounce 1.4s infinite ease-in-out;

    &:nth-child(2) {
      animation-delay: 0.14s;
    }

    &:nth-child(3) {
      animation-delay: 0.28s;
    }
  }
}

.waiting-lines {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.waiting-line {
  display: block;
  height: 9px;
  border-radius: 999px;
}

.waiting-line-strong {
  width: 84%;
}

.waiting-line:not(.waiting-line-strong) {
  width: 58%;
}

.waiting-line-soft {
  width: 42%;
}

.fade-fast-enter-active,
.fade-fast-leave-active {
  transition: opacity 0.28s ease;
}

.fade-fast-enter-from,
.fade-fast-leave-to {
  opacity: 0;
}

@keyframes waiting-dot-bounce {
  0%, 80%, 100% {
    transform: translateY(0);
    opacity: 0.35;
  }

  40% {
    transform: translateY(-4px);
    opacity: 1;
  }
}

@keyframes streaming-wave {
  0%, 100% {
    transform: scaleY(0.7);
    opacity: 0.45;
  }

  50% {
    transform: scaleY(1.15);
    opacity: 1;
  }
}

@keyframes bubble-rise {
  from {
    opacity: 0;
    transform: translateY(6px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
