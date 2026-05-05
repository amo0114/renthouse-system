<script setup lang="ts">
/**
 * AI 对话模块 - 错误段渲染器
 */
import { type PropType } from 'vue'
import type { Segment } from '../../domain/types'

type ErrorSegment = Extract<Segment, { kind: 'error' }>

defineProps({
  segment: {
    type: Object as PropType<ErrorSegment>,
    required: true
  }
})
</script>

<template>
  <div class="error-segment">
    <span class="error-icon" aria-hidden="true">⚠️</span>
    <span class="error-text">{{ segment.message }}</span>
  </div>
</template>

<style scoped lang="scss">
.error-segment {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(229, 62, 62, 0.08);
  color: #c53030;
  font-size: 13px;
  line-height: 1.5;
  border: 1px solid rgba(229, 62, 62, 0.16);
}
.error-icon {
  font-size: 14px;
  flex-shrink: 0;
}
.error-text {
  word-break: break-word;
}
</style>
