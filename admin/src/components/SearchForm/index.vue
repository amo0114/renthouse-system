<template>
  <div class="search-form-container flex-shrink-0">
    <el-form 
      :inline="true" 
      class="form-inner"
      @submit.prevent="handleSearch"
    >
      <div class="form-fields">
        <slot />
      </div>
      <el-form-item class="action-buttons">
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        <slot name="extra" />
      </el-form-item>
    </el-form>
    
    <div class="toolbar-right" v-if="$slots.right">
      <slot name="right" />
    </div>
  </div>
</template>

<script setup>
import { Search, Refresh } from '@element-plus/icons-vue'

const emit = defineEmits(['search', 'reset'])

function handleSearch() {
  emit('search')
}

function handleReset() {
  emit('reset')
}
</script>

<style scoped>
.search-form-container {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  padding: 16px 20px;
  background-color: var(--bg-panel);
  border-radius: var(--radius-card);
  border: 1px solid var(--border-subtle);
}

.form-inner {
  flex: 1;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
}

.form-fields {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

:deep(.el-form-item) {
  margin-bottom: 0 !important;
  margin-right: 0 !important;
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

@media (max-width: 768px) {
  .search-form-container {
    flex-direction: column;
    align-items: stretch;
    gap: 16px;
  }
  
  .form-inner {
    flex-direction: column;
    align-items: stretch;
  }
  
  .form-fields {
    flex-wrap: wrap;
  }

  .toolbar-right {
    justify-content: flex-start;
  }
}
</style>
