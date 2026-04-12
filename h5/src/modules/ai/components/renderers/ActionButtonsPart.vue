<script setup lang="ts">
/**
 * AI 对话模块 - 操作按钮渲染器
 */

import { computed, type PropType } from 'vue'
import type { ActionButtonsPart } from '../../domain/types'

const props = defineProps({
  part: {
    type: Object as PropType<ActionButtonsPart>,
    required: true
  }
})

interface ActionButton {
  key: string
  label: string
  action?: string
  payload?: Record<string, unknown>
}

const buttons = computed<ActionButton[]>(() => props.part.data?.buttons || [])

function onClick(btn: ActionButton) {
  // 预留：后续可接入行为埋点/路由跳转
  console.log('ai action click:', btn)
}
</script>

<template>
  <div class="action-list">
    <button
      v-for="(btn, index) in buttons"
      :key="btn.key || index"
      type="button"
      class="action-btn"
      @click="onClick(btn)"
    >
      {{ btn.label || '操作' }}
    </button>
  </div>
</template>

<style scoped lang="scss">
.action-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 8px;
}

.action-btn {
  padding: 4px 10px;
  border: 1px solid var(--ai-primary, #16a085);
  background: var(--ai-surface, #fff);
  color: var(--ai-primary, #16a085);
  border-radius: 12px;
  font-size: 12px;
  cursor: pointer;
  transition: all var(--ai-transition-fast, 0.15s);

  &:active {
    background: var(--ai-primary-light, #e8f8f5);
  }
}
</style>
