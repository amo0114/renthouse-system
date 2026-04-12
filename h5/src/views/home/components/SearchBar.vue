<template>
  <div class="search-section">
    <div class="search-bar">
      <van-icon name="search" size="18" :color="primaryColor" />
      <input
        v-model.trim="keyword"
        class="search-input"
        type="text"
        placeholder="搜索小区、商圈、地铁站"
        @keyup.enter="handleSearch"
      />
      <button class="search-btn" type="button" @click="handleSearch">找房子</button>
    </div>
    <div class="hot-tags">
      <span class="tag-label">热门:</span>
      <button
        type="button"
        class="tag-item"
        v-for="tag in hotTags"
        :key="tag.value"
        @click="$emit('tagClick', tag)"
      >{{ tag.label }}</button>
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
  padding: 14px 16px 18px;
  margin-bottom: 12px;
  // 主 CTA 突出效果：轻微阴影提升层级感
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
  border-radius: 0 0 16px 16px;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: $bg-muted;
  border-radius: 28px;
  box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.05);
  transition: all 0.25s ease;
  border: 1.5px solid transparent;

  &:focus-within {
    background: #fff;
    border-color: $primary;
    box-shadow: 0 0 0 3px rgba($primary, 0.12), inset 0 1px 3px rgba(0, 0, 0, 0.03);
  }

  .search-input {
    flex: 1;
    font-size: 15px;
    color: $text-1;
    background: transparent;
    border: none;
    outline: none;
    &::placeholder {
      color: $text-3;
    }
  }

  .search-btn {
    // 触控热区扩展至 44x44px
    min-height: 44px;
    padding: 0 20px;
    border-radius: 22px;
    border: none;
    background: linear-gradient(135deg, $primary, #1abc9c);
    color: #fff;
    font-size: 14px;
    font-weight: 600;
    line-height: 44px;
    box-shadow: 0 2px 8px rgba($primary, 0.3);
    transition: all 0.2s ease;

    &:active {
      transform: scale(0.96);
      box-shadow: 0 1px 4px rgba($primary, 0.25);
    }
  }
}

.hot-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 14px;
  overflow-x: auto;
  white-space: nowrap;
  -webkit-overflow-scrolling: touch;
  padding-bottom: 2px;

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
    padding: 6px 12px;
    font-size: 12px;
    color: $text-2;
    background: rgba($primary, 0.08);
    border: none;
    border-radius: 14px;
    border: 0.5px solid rgba($primary, 0.15);
    transition: all 0.2s;

    &:active {
      background: rgba($primary, 0.18);
      color: $primary;
      transform: scale(0.97);
    }
  }
}
</style>
