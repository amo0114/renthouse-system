<script setup lang="ts">
/**
 * AI 对话模块 - 头部组件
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
  return props.title || '新会话'
})
</script>

<template>
  <header class="ai-chat-header">
    <div class="header-left">
      <button
        type="button"
        class="header-btn history-btn"
        :disabled="isBusy"
        @click="emit('open-history')"
        aria-label="历史会话"
      >
        <van-icon name="records" size="18" />
      </button>
    </div>

    <div class="header-center">
      <span class="ai-avatar">🤖</span>
      <div class="header-titles">
        <span class="ai-name">小寓·智能助手</span>
        <span class="session-title">{{ displayTitle }}</span>
      </div>
    </div>

    <div class="header-right">
      <button
        type="button"
        class="header-btn close-btn"
        @click="emit('close')"
        aria-label="关闭"
      >
        <van-icon name="cross" size="18" />
      </button>
    </div>
  </header>
</template>

<style scoped lang="scss">
.ai-chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  background: var(--ai-surface);
  border-bottom: 1px solid var(--ai-border);
  flex-shrink: 0;
  min-height: var(--ai-header-height, 52px);
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
}

.header-center {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  justify-content: center;
  min-width: 0;
}

.header-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: none;
  background: transparent;
  color: var(--ai-text-secondary);
  border-radius: 50%;
  cursor: pointer;
  transition: all var(--ai-transition-fast);
  padding: 0;

  &:hover:not(:disabled) {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
  }

  &:active:not(:disabled) {
    transform: scale(0.95);
  }

  &:disabled {
    opacity: 0.5;
    cursor: not-allowed;
  }
}

.history-btn {
  color: var(--ai-primary);
}

.close-btn {
  color: var(--ai-text-tertiary);

  &:hover:not(:disabled) {
    background: var(--ai-error-light);
    color: var(--ai-error);
  }
}

.ai-avatar {
  font-size: 22px;
  line-height: 1;
}

.header-titles {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  min-width: 0;
}

.ai-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--ai-text);
}

.session-title {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
