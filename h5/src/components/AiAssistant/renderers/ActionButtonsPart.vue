<template>
  <div class="action-list">
    <button
      v-for="(btn, index) in buttons"
      :key="btn.key || index"
      class="action-btn"
      type="button"
      @click="onClick(btn)"
    >
      {{ btn.label || '操作' }}
    </button>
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

const buttons = computed(() => props.part?.data?.buttons || [])

const onClick = (btn) => {
  // 预留：后续可接入行为埋点/路由跳转
  console.log('ai action click:', btn)
}
</script>

<style scoped lang="scss">
.action-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 8px;
}

.action-btn {
  padding: 4px 10px;
  border: 1px solid #16a085;
  background: #fff;
  color: #16a085;
  border-radius: 12px;
  font-size: 12px;
}
</style>
