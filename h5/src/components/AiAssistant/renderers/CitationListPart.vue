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

<script setup>
import { computed } from 'vue'

const props = defineProps({
  part: {
    type: Object,
    required: true
  }
})

const citations = computed(() => props.part?.data?.items || [])
</script>

<style scoped lang="scss">
.citation-list {
  margin-top: 8px;
}

.citation-title {
  font-size: 12px;
  color: #64748b;
  margin-bottom: 6px;
}

.citation-item {
  display: block;
  font-size: 12px;
  line-height: 1.6;
  color: #0f766e;
  text-decoration: underline;
}
</style>
