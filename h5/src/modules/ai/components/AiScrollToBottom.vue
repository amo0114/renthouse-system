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
    <div
      v-show="visible"
      class="ai-scroll-to-bottom"
      @click="emit('click')"
    >
      <van-icon name="arrow-down" size="16" />
      <span class="scroll-text">回到底部</span>
    </div>
  </transition>
</template>

<style scoped lang="scss">
.ai-scroll-to-bottom {
  position: absolute;
  right: 16px;
  bottom: 70px;
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 8px 12px;
  border-radius: 20px;
  background: var(--ai-surface);
  box-shadow: 0 2px 8px var(--ai-shadow-lg);
  cursor: pointer;
  z-index: 10;
  color: var(--ai-text-secondary);
  font-size: 12px;
  transition: all var(--ai-transition-fast);

  &:active {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
  }
}

.scroll-text {
  display: none;
}

@media (min-width: 375px) {
  .scroll-text {
    display: inline;
  }
}

.scroll-btn-enter-active,
.scroll-btn-leave-active {
  transition: all var(--ai-transition-normal);
}

.scroll-btn-enter-from,
.scroll-btn-leave-to {
  opacity: 0;
  transform: translateY(8px);
}
</style>
