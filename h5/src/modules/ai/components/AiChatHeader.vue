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
      <h1 class="header-title">{{ displayTitle }}</h1>
      <span class="header-subtitle">租房助手</span>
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
  padding: 12px 16px;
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
  flex-direction: column;
  align-items: center;
  min-width: 0;
  cursor: pointer;
  padding: 0 8px;

  &:active {
    opacity: 0.7;
  }
}

.header-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--ai-text);
  margin: 0;
  line-height: 1.2;
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.header-subtitle {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  margin-top: 2px;
}

// 暗色模式
.dark {
  .header-btn:active:not(:disabled) {
    background: var(--ai-border);
  }
}
</style>
