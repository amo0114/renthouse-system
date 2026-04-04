<template>
  <div
    ref="containerRef"
    class="pagination-container"
    :class="{
      'pagination-container--with-info': activeShowInfo,
      'pagination-container--solo': !activeShowInfo
    }"
  >
    <div v-if="activeShowInfo" class="pagination-info">
      <span class="pagination-info__total">共 {{ normalizedTotal }} 条</span>
      <span class="pagination-info__page">第 {{ currentPage }} / {{ totalPages }} 页</span>
    </div>

    <div class="pagination-controls">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="normalizedPageSizes"
        :total="normalizedTotal"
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
import { computed, onMounted, onUnmounted, ref } from 'vue'

const FULL_LAYOUT = 'sizes, prev, pager, next, jumper'
const MEDIUM_LAYOUT = 'prev, pager, next, jumper'
const COMPACT_LAYOUT = 'prev, pager, next'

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
    default: ''
  },
  layoutMode: {
    type: String,
    default: 'auto',
    validator: (value) => ['auto', 'full', 'compact'].includes(value)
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

function toNumber(value, fallback) {
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : fallback
}

const containerRef = ref(null)
const containerWidth = ref(typeof window !== 'undefined' ? window.innerWidth : 1280)

let resizeObserver = null

onMounted(() => {
  if (!containerRef.value) return

  containerWidth.value = containerRef.value.clientWidth || containerWidth.value

  resizeObserver = new ResizeObserver(([entry]) => {
    containerWidth.value = entry?.contentRect?.width || containerWidth.value
  })

  resizeObserver.observe(containerRef.value)
})

onUnmounted(() => {
  resizeObserver?.disconnect()
})

const resolvedLayoutMode = computed(() => {
  if (props.layoutMode === 'full' || props.layoutMode === 'compact') {
    return props.layoutMode
  }

  if (containerWidth.value >= 1200) {
    return 'full'
  }

  if (containerWidth.value >= 768) {
    return 'medium'
  }

  return 'compact'
})

const activeLayout = computed(() => {
  if (props.layout) {
    return props.layout
  }

  if (resolvedLayoutMode.value === 'full') {
    return FULL_LAYOUT
  }

  if (resolvedLayoutMode.value === 'medium') {
    return MEDIUM_LAYOUT
  }

  return COMPACT_LAYOUT
})

const activeShowInfo = computed(() => {
  return props.showInfo && resolvedLayoutMode.value === 'full'
})

const activePagerCount = computed(() => {
  if (resolvedLayoutMode.value === 'compact') {
    return Math.min(props.pagerCount, 5)
  }

  if (resolvedLayoutMode.value === 'medium') {
    return Math.min(props.pagerCount, 7)
  }

  return props.pagerCount
})

const normalizedTotal = computed(() => Math.max(0, toNumber(props.total, 0)))

const normalizedLimit = computed(() => Math.max(1, toNumber(props.limit, 10)))

const normalizedPage = computed(() => Math.max(1, toNumber(props.page, 1)))

const normalizedPageSizes = computed(() => {
  const source = Array.isArray(props.pageSizes) && props.pageSizes.length > 0
    ? props.pageSizes
    : [10, 20, 50, 100]

  return source
    .map((item) => Math.max(1, toNumber(item, 10)))
    .filter((item, index, array) => array.indexOf(item) === index)
})

const currentPage = computed({
  get: () => normalizedPage.value,
  set: (value) => emit('update:page', Math.max(1, toNumber(value, 1)))
})

const pageSize = computed({
  get: () => normalizedLimit.value,
  set: (value) => emit('update:limit', Math.max(1, toNumber(value, 10)))
})

const totalPages = computed(() => {
  return Math.max(1, Math.ceil(normalizedTotal.value / normalizedLimit.value))
})

function handleSizeChange(value) {
  const nextLimit = Math.max(1, toNumber(value, 10))
  emit('update:page', 1)
  emit('update:limit', nextLimit)
  emit('pagination', { page: 1, limit: nextLimit })
}

function handleCurrentChange(value) {
  const nextPage = Math.max(1, toNumber(value, 1))
  emit('update:page', nextPage)
  emit('pagination', { page: nextPage, limit: normalizedLimit.value })
}
</script>

<style lang="scss" scoped>
.pagination-container {
  min-width: 0;
  padding: 20px 0;
}

.pagination-container--with-info {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 16px;
}

.pagination-container--solo {
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.pagination-info {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-size: 13px;
  color: var(--text-secondary);

  &__total {
    font-weight: 500;
    color: var(--text-primary);
  }
}

.pagination-controls {
  display: flex;
  justify-content: flex-end;
  min-width: max-content;
}

:deep(.el-pagination) {
  flex-wrap: nowrap;
  white-space: nowrap;
}

@media (max-width: 768px) {
  .pagination-container--solo {
    justify-content: center;
  }

  .pagination-controls {
    width: 100%;
  }

  .pagination-container--solo .pagination-controls {
    justify-content: center;
  }
}
</style>
