<script setup lang="ts">
/**
 * AI 对话模块 - 回到底部按钮组件
 */

defineProps({
  visible: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits<{
  click: []
}>()
</script>

<template>
  <transition name="scroll-btn">
    <button
      v-show="visible"
      type="button"
      class="ai-scroll-to-bottom"
      aria-label="查看最新回复"
      @click="emit('click')"
    >
      <van-icon name="arrow-down" size="14" />
      <span class="scroll-btn-label">最新回复</span>
    </button>
  </transition>
</template>

<style scoped lang="scss">
.ai-scroll-to-bottom {
  position: absolute;
  right: 16px;
  bottom: calc(108px + env(safe-area-inset-bottom));
  min-width: 92px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 0 14px;
  border: 1px solid var(--ai-border);
  border-radius: 999px;
  background: var(--ai-surface-glass);
  backdrop-filter: blur(12px);
  box-shadow: var(--ai-shadow-elevated);
  cursor: pointer;
  z-index: 20;
  color: var(--ai-text-secondary);
  transition: all 0.2s var(--ai-easing);

  &:active {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
    transform: translateY(1px);
  }
}

.scroll-btn-label {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.scroll-btn-enter-active,
.scroll-btn-leave-active {
  transition: all 0.25s var(--ai-easing);
}

.scroll-btn-enter-from,
.scroll-btn-leave-to {
  opacity: 0;
  transform: translateY(10px) scale(0.96);
}
</style>
