<template>
  <el-form 
    :model="modelValue" 
    :inline="true" 
    class="search-form"
    @submit.prevent="handleSearch"
  >
    <slot />
    <el-form-item>
      <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <slot name="extra" />
    </el-form-item>
  </el-form>
</template>

<script setup>
import { Search, Refresh } from '@element-plus/icons-vue'

const props = defineProps({
  modelValue: {
    type: Object,
    default: () => ({})
  }
})

const emit = defineEmits(['update:modelValue', 'search', 'reset'])

function handleSearch() {
  emit('search')
}

function handleReset() {
  const resetForm = {}
  Object.keys(props.modelValue).forEach(key => {
    resetForm[key] = undefined
  })
  emit('update:modelValue', resetForm)
  emit('reset')
}
</script>
