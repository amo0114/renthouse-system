<script setup lang="ts">
/**
 * AI 对话模块 - 错误/未知类型渲染器
 */

import { computed, type PropType } from 'vue'
import type { ErrorNoticePart } from '../../domain/types'

const props = defineProps({
  part: {
    type: Object as PropType<ErrorNoticePart>,
    required: true
  }
})

const text = computed(() => props.part.data?.message || '收到暂未支持的消息类型')
</script>

<template>
  <div class="unknown-part">
    {{ text }}
  </div>
</template>

<style scoped lang="scss">
.unknown-part {
  margin-top: 8px;
  color: var(--ai-warning, #b45309);
  font-size: 12px;
  background: var(--ai-warning-light, #fffbeb);
  border: 1px solid #fde68a;
  border-radius: 8px;
  padding: 8px;
}
</style>
