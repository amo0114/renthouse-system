<template>
  <div class="search-section">
    <div class="search-bar">
      <van-icon name="search" size="16" :color="primaryColor" />
      <input
        v-model.trim="keyword"
        class="search-input"
        type="text"
        placeholder="搜索小区、商圈、地铁站"
        @keyup.enter="handleSearch"
      />
      <button class="search-btn" type="button" @click="handleSearch">搜索</button>
    </div>
    <div class="hot-tags">
      <span class="tag-label">热门:</span>
      <span
        class="tag-item"
        v-for="tag in hotTags"
        :key="tag.value"
        @click="$emit('tagClick', tag)"
      >{{ tag.label }}</span>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  modelValue: {
    type: String,
    default: ''
  },
  hotTags: {
    type: Array,
    default: () => []
  }
})

const emit = defineEmits(['update:modelValue', 'search', 'tagClick'])

const primaryColor = '#16a085'
const keyword = ref(props.modelValue)

watch(() => props.modelValue, (val) => {
  keyword.value = val
})

const handleSearch = () => {
  emit('update:modelValue', keyword.value)
  emit('search', keyword.value)
}
</script>

<style lang="scss" scoped>
$primary: $primary-color;
$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;
$bg-card: #fff;
$bg-muted: #f5f5f5;

.search-section {
  background: $bg-card;
  padding: 12px 16px 16px;
  margin-bottom: 12px;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  background: $bg-muted;
  border-radius: 24px;
  box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.05);
  transition: all 0.2s;

  &:active {
    background: #eee;
  }

  .search-input {
    flex: 1;
    font-size: 14px;
    color: $text-1;
    background: transparent;
    border: none;
    outline: none;
  }

  .search-btn {
    height: 28px;
    padding: 0 12px;
    border-radius: 14px;
    border: none;
    background: $primary;
    color: #fff;
    font-size: 12px;
    line-height: 28px;
  }
}

.hot-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  overflow-x: auto;
  white-space: nowrap;
  -webkit-overflow-scrolling: touch;

  &::-webkit-scrollbar {
    display: none;
  }

  .tag-label {
    font-size: 12px;
    color: $text-3;
    flex-shrink: 0;
  }

  .tag-item {
    flex-shrink: 0;
    padding: 4px 10px;
    font-size: 12px;
    color: $text-2;
    background: rgba($primary, 0.08);
    border-radius: 12px;
    transition: all 0.2s;

    &:active {
      background: rgba($primary, 0.15);
      color: $primary;
    }
  }
}
</style>
