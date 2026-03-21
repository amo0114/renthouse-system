<script setup lang="ts">
/**
 * AI 对话模块 - 头部组件
 */

import { computed } from 'vue'
import AiBrandIcon from './AiBrandIcon.vue'

import type { StreamPhase } from '../domain/types'

const props = defineProps<{
  title: string
  isBusy: boolean
  phase: StreamPhase
}>()

const emit = defineEmits<{
  'open-history': []
  close: []
}>()

const displayTitle = computed(() => props.title || '私人管家')

const statusInfo = computed(() => {
  if (props.phase === 'streaming') return { text: 'AI 正在输入...', busy: true }
  if (props.phase === 'sending') return { text: '连接中...', busy: true }
  if (props.phase === 'session_preparing') return { text: '准备会话...', busy: true }
  if (props.phase === 'history_loading') return { text: '加载记录...', busy: true }
  return { text: '在线为您服务', busy: false }
})
</script>

<template>
  <header class="ai-chat-header">
    <button
      type="button"
      class="header-btn"
      aria-label="打开历史咨询"
      @click="emit('open-history')"
    >
      <van-icon name="bars" size="20" />
    </button>

    <div class="header-center" @click="emit('open-history')">
      <div class="header-brand">
        <div class="brand-icon">
          <AiBrandIcon />
        </div>
        <div class="brand-text">
          <h1 class="header-title">{{ displayTitle }}</h1>
          <div class="header-status">
            <span class="status-dot" :class="{ busy: statusInfo.busy }"></span>
            <span class="status-text">{{ statusInfo.text }}</span>
          </div>
        </div>
      </div>
    </div>

    <button
      type="button"
      class="header-btn"
      aria-label="关闭对话"
      @click="emit('close')"
    >
      <van-icon name="cross" size="20" />
    </button>
  </header>
</template>

<style scoped lang="scss">
.ai-chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: calc(env(safe-area-inset-top) + 10px) 14px 12px;
  background: var(--ai-surface-glass);
  backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--ai-border-subtle);
  flex-shrink: 0;
}

.header-btn {
  width: 40px;
  height: 40px;
  border: 1px solid transparent;
  border-radius: 12px;
  background: transparent;
  color: var(--ai-text-secondary);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  transition: all 0.2s var(--ai-easing);

  &:active:not(:disabled) {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
    border-color: rgba(31, 91, 73, 0.12);
  }

  &:disabled {
    opacity: 0.45;
  }
}

.header-center {
  flex: 1;
  min-width: 0;
}

.header-brand {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-width: 0;
}

.brand-icon {
  width: 34px;
  height: 34px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--ai-primary-light);
  color: var(--ai-primary);
  border: 1px solid rgba(31, 91, 73, 0.14);
  flex-shrink: 0;

  :deep(svg) {
    width: 18px;
    height: 18px;
  }
}

.brand-text {
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.header-title {
  margin: 0;
  max-width: 180px;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.3;
  color: var(--ai-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.header-status {
  margin-top: 2px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--ai-text-tertiary);
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #2f8b64;
  box-shadow: 0 0 0 4px rgba(47, 139, 100, 0.08);

  &.busy {
    background: #b8873f;
    box-shadow: 0 0 0 4px rgba(184, 135, 63, 0.1);
    animation: pulse 1.3s ease-in-out infinite;
  }
}

.status-text {
  white-space: nowrap;
}

@keyframes pulse {
  0%, 100% {
    opacity: 0.45;
  }

  50% {
    opacity: 1;
  }
}
</style>
