<template>
  <div ref="containerRef" class="pagination-container">
    <div v-if="activeShowInfo" class="pagination-info">
      <span class="pagination-info__total">共 {{ total }} 条</span>
      <span class="pagination-info__page">
        第 {{ currentPage }} / {{ totalPages }} 页
      </span>
    </div>
    <div class="pagination-controls">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="pageSizes"
        :total="total"
        :background="true"
        :layout="activeLayout"
        :pager-count="activePagerCount"
        @size-change="handleSizeChange"
        @current-change="handleCurrentChange"
      />
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'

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
  },
  layoutMode: {
    type: String,
    default: 'auto',
    validator: (val) => ['auto', 'full', 'compact'].includes(val)
  },
  showInfo: {
    type: Boolean,
    default: true
  },
  pagerCount: {
    type: Number,
    default: 7
  }
})

const emit = defineEmits(['update:page', 'update:limit', 'pagination'])

const containerRef = ref(null)
const containerWidth = ref(0)
let resizeObserver = null

onMounted(() => {
  resizeObserver = new ResizeObserver((entries) => {
    for (const entry of entries) {
      containerWidth.value = entry.contentRect.width
    }
  })
  if (containerRef.value) {
    resizeObserver.observe(containerRef.value)
  }
})

onUnmounted(() => {
  if (resizeObserver) {
    resizeObserver.disconnect()
  }
})

const activeShowInfo = computed(() => {
  if (props.layoutMode === 'compact') return false
  if (props.layoutMode === 'auto') {
    if (containerWidth.value > 0 && containerWidth.value < 1200) {
      return false
    }
  }
  return props.showInfo
})

const activeLayout = computed(() => {
  if (props.layoutMode === 'compact') return 'prev, pager, next'
  if (props.layoutMode === 'full') return props.layout
  if (props.layoutMode === 'auto') {
    if (containerWidth.value === 0) return props.layout // initial render
    if (containerWidth.value >= 1200) {
      return props.layout
    } else if (containerWidth.value >= 900) {
      return 'prev, pager, next, jumper'
    } else {
      return 'prev, pager, next'
    }
  }
  return props.layout
})

const activePagerCount = computed(() => {
  if (props.layoutMode === 'compact') return 5
  if (props.layoutMode === 'auto' && containerWidth.value > 0 && containerWidth.value < 768) {
    return 5
  }
  return props.pagerCount
})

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
  min-width: 0;
  
  @media (max-width: 768px) {
    flex-direction: column;
    align-items: center;
  }
}

.pagination-info {
  flex-shrink: 1; /* Allow info to shrink if needed */
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 13px;
  color: var(--text-secondary);
  white-space: nowrap;
  
  &__total {
    font-weight: 500;
    color: var(--text-primary);
  }
}

.pagination-controls {
  flex-shrink: 0; /* Do NOT shrink the controls */
  margin-left: auto;
  display: flex;
  justify-content: flex-end;
  
  :deep(.el-pagination) {
    flex-wrap: nowrap;
    white-space: nowrap;
  }
}

@media (max-width: 768px) {
  .pagination-controls {
    margin-left: 0;
    justify-content: center;
  }
}
</style>
