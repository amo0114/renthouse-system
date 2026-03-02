<template>
  <div class="unknown-part">
    {{ text }}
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

const text = computed(() => props.part?.data?.message || '收到暂未支持的消息类型')
</script>

<style scoped lang="scss">
.unknown-part {
  margin-top: 8px;
  color: #b45309;
  font-size: 12px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 8px;
  padding: 8px;
}
</style>
