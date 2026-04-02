<template>
  <div class="pagination-container">
    <div class="pagination-info">
      <span class="pagination-info__total">共 {{ total }} 条</span>
      <span class="pagination-info__page">
        第 {{ currentPage }} / {{ totalPages }} 页
      </span>
    </div>
    <el-pagination
      v-model:current-page="currentPage"
      v-model:page-size="pageSize"
      :page-sizes="pageSizes"
      :total="total"
      :background="true"
      :layout="layout"
      @size-change="handleSizeChange"
      @current-change="handleCurrentChange"
    />
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  total: {
    type: Number,
    default: 0
  },
  page: {
    type: Number,
    default: 1
  },
  limit: {
    type: Number,
    default: 10
  },
  pageSizes: {
    type: Array,
    default: () => [10, 20, 50, 100]
  },
  layout: {
    type: String,
    default: 'sizes, prev, pager, next, jumper'
  }
})

const emit = defineEmits(['update:page', 'update:limit', 'pagination'])

const currentPage = computed({
  get: () => props.page,
  set: (val) => emit('update:page', val)
})

const pageSize = computed({
  get: () => props.limit,
  set: (val) => emit('update:limit', val)
})

const totalPages = computed(() => {
  return Math.max(1, Math.ceil(props.total / props.limit))
})

function handleSizeChange(val) {
  emit('pagination', { page: 1, limit: val })
}

function handleCurrentChange(val) {
  emit('pagination', { page: val, limit: props.limit })
}
</script>

<style lang="scss" scoped>
.pagination-container {
  padding: 20px 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  
  @media (max-width: 768px) {
    flex-direction: column;
    align-items: flex-start;
  }
}

.pagination-info {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 13px;
  color: var(--text-secondary);
  
  &__total {
    font-weight: 500;
    color: var(--text-primary);
  }
}
</style>
