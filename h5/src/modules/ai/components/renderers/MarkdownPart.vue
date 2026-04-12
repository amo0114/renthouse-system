<script setup lang="ts">
/**
 * AI 对话模块 - Markdown 内容渲染器
 */

import { computed, type PropType } from 'vue'
import { useRouter } from 'vue-router'
import type { MarkdownTextPart } from '../../domain/types'

const props = defineProps({
  part: {
    type: Object as PropType<MarkdownTextPart>,
    required: true
  }
})

const router = useRouter()

const htmlContent = computed(() => props.part.html || '')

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
