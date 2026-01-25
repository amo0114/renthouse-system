<template>
  <el-tag v-if="label" :type="tagType" v-bind="$attrs">
    {{ label }}
  </el-tag>
  <span v-else>{{ value }}</span>
</template>

<script setup>
import { ref, watch, onMounted, computed } from 'vue'
import { getDictList } from '@/api/dict'

defineOptions({
  name: 'DictTag',
  inheritAttrs: false
})

const props = defineProps({
  code: {
    type: String,
    required: true
  },
  value: {
    type: [String, Number],
    default: undefined
  },
  // 标签类型映射 { value: 'success' | 'warning' | 'danger' | 'info' }
  typeMap: {
    type: Object,
    default: () => ({})
  }
})

const options = ref([])

// 字典缓存
const dictCache = new Map()

const label = computed(() => {
  // 优先使用 options 中的 label
  const item = options.value.find(item => item.value === props.value)
  if (item) return item.label
  // 如果没找到，尝试使用 value 作为 label
  return props.value || ''
})

const tagType = computed(() => {
  return props.typeMap[props.value] || ''
})

async function fetchOptions() {
  if (!props.code) return
  
  if (dictCache.has(props.code)) {
    options.value = dictCache.get(props.code)
    return
  }
  
  try {
    const res = await getDictList(props.code)
    const data = res.data || []
    options.value = data
    dictCache.set(props.code, data)
  } catch (error) {
    console.error('获取字典失败:', error)
  }
}

watch(() => props.code, () => {
  fetchOptions()
}, { immediate: false })

onMounted(() => {
  fetchOptions()
})
</script>
