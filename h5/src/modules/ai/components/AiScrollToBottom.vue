<script setup lang="ts">
/**
 * AI 对话模块 - 回到底部按钮组件
 */

import { type PropType } from 'vue'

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
      @click="emit('click')"
    >
      <van-icon name="arrow-down" size="14" />
    </button>
  </transition>
</template>

<style scoped lang="scss">
.ai-scroll-to-bottom {
  position: absolute;
  right: 16px;
  bottom: 16px;
  width: 40px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: var(--ai-surface);
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.12);
  cursor: pointer;
  z-index: 10;
  color: var(--ai-text-secondary);
  transition: all 0.2s ease;

  &:active {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
    transform: scale(0.95);
  }
}

.scroll-btn-enter-active,
.scroll-btn-leave-active {
  transition: all 0.25s ease;
}

.scroll-btn-enter-from,
.scroll-btn-leave-to {
  opacity: 0;
  transform: translateY(8px) scale(0.9);
}
</style>
