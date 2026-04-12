<script setup lang="ts">
/**
 * AI 对话模块 - 引用列表渲染器
 */

import { computed, type PropType } from 'vue'
import type { CitationListPart } from '../../domain/types'

const props = defineProps({
  part: {
    type: Object as PropType<CitationListPart>,
    required: true
  }
})

interface CitationItem {
  title?: string
  url: string
}

const citations = computed<CitationItem[]>(() => props.part.data?.items || [])
</script>

<template>
  <div class="citation-list">
    <div class="citation-title">参考来源</div>
    <a
      v-for="(item, index) in citations"
      :key="item.url || index"
      class="citation-item"
      :href="item.url"
      target="_blank"
      rel="noopener noreferrer"
    >
      {{ item.title || item.url }}
    </a>
  </div>
</template>

<style scoped lang="scss">
.citation-list {
  margin-top: 8px;
}

.citation-title {
  font-size: 12px;
  color: var(--ai-text-secondary, #64748b);
  margin-bottom: 6px;
}

.citation-item {
  display: block;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ai-primary, #0f766e);
  text-decoration: underline;
  transition: color var(--ai-transition-fast, 0.15s);

  &:hover {
    color: var(--ai-primary-dark, #0d5d57);
  }
}
</style>
