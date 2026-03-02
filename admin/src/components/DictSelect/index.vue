<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    :clearable="clearable"
    :disabled="disabled"
    :multiple="multiple"
    :loading="loading"
    v-bind="$attrs"
    @update:model-value="handleChange"
  >
    <el-option
      v-for="item in options"
      :key="item.value"
      :label="item.label"
      :value="item.value"
    />
  </el-select>
</template>

<script setup>
import { ref, watch, onMounted } from 'vue'
import { getDictList } from '@/api/dict'

defineOptions({
  name: 'DictSelect',
  inheritAttrs: false
})

const props = defineProps({
  modelValue: {
    type: [String, Number, Array],
    default: undefined
  },
  code: {
    type: String,
    required: true
  },
  placeholder: {
    type: String,
    default: '请选择'
  },
  clearable: {
    type: Boolean,
    default: true
  },
  disabled: {
    type: Boolean,
    default: false
  },
  multiple: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue', 'change'])

const loading = ref(false)
const options = ref([])

// 字典缓存
const dictCache = new Map()

async function fetchOptions() {
  if (!props.code) return
  
  // 优先使用缓存
  if (dictCache.has(props.code)) {
    options.value = dictCache.get(props.code)
    return
  }
  
  loading.value = true
  try {
    const res = await getDictList(props.code)
    const data = res.data || []
    options.value = data
    dictCache.set(props.code, data)
  } catch (error) {
    console.error('获取字典失败:', error)
    options.value = []
  } finally {
    loading.value = false
  }
}

function handleChange(val) {
  emit('update:modelValue', val)
  emit('change', val)
}

watch(() => props.code, () => {
  fetchOptions()
}, { immediate: false })

onMounted(() => {
  fetchOptions()
})
</script>
