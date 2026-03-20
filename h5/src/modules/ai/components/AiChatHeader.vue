<script setup lang="ts">
/**
 * AI 对话模块 - 头部组件
 *
 * 友好亲和风格：简洁标题 + 会话操作
 */

import { computed } from 'vue'

const props = defineProps<{
  title: string
  isBusy: boolean
}>()

const emit = defineEmits<{
  'open-history': []
  close: []
}>()

const displayTitle = computed(() => {
  return props.title || '新对话'
})
</script>

<template>
  <header class="ai-chat-header">
    <button
      type="button"
      class="header-btn menu-btn"
      :disabled="isBusy"
      @click="emit('open-history')"
      aria-label="历史会话"
    >
      <van-icon name="bars" size="20" />
    </button>

    <div class="header-center" @click="emit('open-history')">
      <div class="header-icon">
        <svg viewBox="0 0 24 24" class="icon-house">
          <path d="M4 12 L12 5 L20 12" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/>
          <rect x="7" y="12" width="10" height="7" rx="1" fill="currentColor"/>
          <rect x="10" y="14" width="4" height="5" rx="0.5" fill="#fff"/>
        </svg>
      </div>
      <div class="header-text">
        <h1 class="header-title">{{ displayTitle }}</h1>
        <span class="header-subtitle">小寓助手</span>
      </div>
    </div>

    <button
      type="button"
      class="header-btn close-btn"
      @click="emit('close')"
      aria-label="关闭"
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
  padding: 10px 16px;
  background: var(--ai-surface);
  border-bottom: 1px solid var(--ai-border-light);
  flex-shrink: 0;
  min-height: 56px;
}

.header-btn {
  width: 40px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--ai-text-secondary);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.2s ease;
  padding: 0;

  &:active:not(:disabled) {
    background: var(--ai-border-light);
    transform: scale(0.95);
  }

  &:disabled {
    opacity: 0.4;
    cursor: not-allowed;
  }
}

.menu-btn {
  color: var(--ai-primary);
}

.close-btn {
  color: var(--ai-text-tertiary);
}

.header-center {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-width: 0;
  cursor: pointer;
  padding: 0 8px;

  &:active {
    opacity: 0.7;
  }
}

.header-icon {
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  color: var(--ai-primary);
}

.icon-house {
  width: 100%;
  height: 100%;
}

.header-text {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 0;
}

.header-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ai-text);
  margin: 0;
  line-height: 1.2;
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.header-subtitle {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  margin-top: 1px;
}

// 暗色模式
.dark {
  .header-btn:active:not(:disabled) {
    background: var(--ai-border);
  }
}
</style>
