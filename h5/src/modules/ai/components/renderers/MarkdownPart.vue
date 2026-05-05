<script setup lang="ts">
/**
 * AI 对话模块 - Markdown 文本段渲染器
 *
 * 接受 segment（不是 part），渲染 segment.html。
 */

import { computed, type PropType } from 'vue'
import { useRouter } from 'vue-router'
import type { Segment } from '../../domain/types'

type TextSegment = Extract<Segment, { kind: 'text' }>

const props = defineProps({
  segment: {
    type: Object as PropType<TextSegment>,
    required: true
  }
})

const router = useRouter()
const htmlContent = computed(() => props.segment.html || '')

function handleClick(e: MouseEvent) {
  const target = e.target as HTMLElement
  const anchor = target.closest('a')
  if (!anchor) return
  const href = anchor.getAttribute('href')
  if (href && href.startsWith('/')) {
    e.preventDefault()
    router.push(href)
  }
}
</script>

<template>
  <div class="md-content ai-markdown-content" v-html="htmlContent" @click="handleClick"></div>
</template>

<style scoped lang="scss">
.md-content {
  width: 100%;
}
</style>
