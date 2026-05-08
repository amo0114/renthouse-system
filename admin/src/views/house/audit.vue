<template>
  <div class="list-page-shell audit-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">房源审核</h1>
        <p class="page-header__description">聚焦待审核库存。点击「查看并审核」进入详情页核对房源信息后再做审核决策。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input v-model="queryParams.keyword" placeholder="房源标题/地址" clearable style="width: 220px" />
      </el-form-item>
    </SearchForm>

    <div class="summary-bar flex-shrink-0">
      <div class="summary-chip summary-chip--primary">
        <span class="summary-chip__label">当前页待审核</span>
        <span class="summary-chip__value">{{ overviewStats.totalCount }}</span>
      </div>
      <div class="summary-chip summary-chip--warning">
        <span class="summary-chip__label">今日新提交</span>
        <span class="summary-chip__value">{{ overviewStats.todayCount }}</span>
      </div>
    </div>

    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="title" label="房源信息" min-width="240" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="entity-title-row">
                <el-button link type="primary" @click="handleDetail(row)">{{ row.title || '-' }}</el-button>
                <span class="entity-badge">{{ row.roomNum || 0 }}室{{ row.hallNum || 0 }}厅</span>
              </div>
              <div class="entity-subtext">{{ formatAddress(row) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="面积 / 租金" width="150" align="center">
            <template #default="{ row }">
              <div>{{ row.area || '-' }}㎡</div>
              <div class="price-text">¥{{ row.rent || 0 }}/月</div>
            </template>
          </el-table-column>
          <el-table-column label="发布人" width="160">
            <template #default="{ row }">
              <div>{{ row.landlordName || '-' }}</div>
              <div class="entity-subtext">{{ row.landlordPhone || '未提供联系电话' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="110" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="handleDetail(row)">查看并审核</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="table-shell__footer">
        <Pagination
          :total="total"
          :page="queryParams.pageNo"
          :limit="queryParams.pageSize"
          layout-mode="compact"
          :show-info="false"
          @pagination="handlePagination"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getPendingHouseList } from '@/api/house'
import { formatDateTime } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const router = useRouter()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  keyword: '',
  pageNo: 1,
  pageSize: 10
})

const overviewStats = computed(() => {
  const totalCount = tableData.value.length
  const todayCount = tableData.value.filter((item) => {
    if (!item.createTime) return false
    return String(item.createTime).slice(0, 10) === new Date().toISOString().slice(0, 10)
  }).length

  return {
    totalCount,
    todayCount
  }
})

function formatAddress(row) {
  return [row.city, row.district, row.address].filter(Boolean).join(' ') || '-'
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getPendingHouseList(queryParams)
    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取待审核房源失败:', error)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

function handleReset() {
  queryParams.keyword = ''
  queryParams.pageNo = 1
  fetchData()
}

function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

function handleDetail(row) {
  router.push(`/house/detail/${row.id}`)
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.audit-page {
  /* audit-page specific styles */
}

.entity-subtext {
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}

.entity-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.entity-badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  background: var(--surface-muted);
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
