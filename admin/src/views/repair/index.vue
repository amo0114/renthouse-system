<template>
  <div class="list-page-shell repair-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">报修管理</h1>
        <p class="page-header__description">集中查看房源报修、租客信息与处理进展，优先清理待处理与高频问题工单。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="工单编号">
        <el-input v-model="queryParams.orderNo" placeholder="请输入工单编号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="报修类型">
        <DictSelect v-model="queryParams.type" code="repair_type" placeholder="请选择" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="待处理" :value="0" />
          <el-option label="处理中" :value="1" />
          <el-option label="已完成" :value="2" />
          <el-option label="已取消" :value="3" />
          <el-option label="已拒绝" :value="4" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <div class="summary-bar flex-shrink-0">
      <div class="summary-chip summary-chip--warning">
        <span class="summary-chip__label">当前页待处理</span>
        <span class="summary-chip__value">{{ overviewStats.pending }}</span>
      </div>
      <div class="summary-chip summary-chip--primary">
        <span class="summary-chip__label">当前页处理中</span>
        <span class="summary-chip__value">{{ overviewStats.processing }}</span>
      </div>
      <div class="summary-chip summary-chip--success">
        <span class="summary-chip__label">当前页已完成</span>
        <span class="summary-chip__value">{{ overviewStats.completed }}</span>
      </div>
    </div>

    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="orderNo" label="工单编号" width="180" show-overflow-tooltip />
          <el-table-column label="房源信息" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="entity-title-row">
                <el-button v-if="row.houseName" link type="primary" @click="handleViewHouse(row.houseId)">
                  {{ row.houseName }}
                </el-button>
                <span v-else class="text-muted">未关联房源</span>
                <span v-if="row.roomNum" class="entity-badge">{{ row.roomNum }}室</span>
              </div>
              <div v-if="row.houseAddress" class="entity-subtext">{{ row.houseAddress }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="报修标题" min-width="180" show-overflow-tooltip />
          <el-table-column prop="type" label="类型" width="110" align="center">
            <template #default="{ row }">
              {{ getRepairTypeText(row) }}
            </template>
          </el-table-column>
          <el-table-column label="租客信息" width="180">
            <template #default="{ row }">
              <div>{{ row.userName || row.userUsername || '-' }}</div>
              <div class="entity-subtext">{{ row.contactPhone || '未提供联系电话' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="repairStatusMap[row.status]?.type">
                {{ repairStatusMap[row.status]?.text }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="cost" label="维修费用" width="110" align="right">
            <template #default="{ row }">
              {{ row.cost ? `¥${row.cost}` : '-' }}
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="报修时间" width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="handleViewDetail(row)">详情</el-button>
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

    <el-dialog v-model="detailDialogVisible" title="报修详情" width="680px">
      <div class="repair-detail-summary">
        <div>
          <div class="repair-detail-summary__label">工单编号</div>
          <div class="repair-detail-summary__value">{{ currentRepair.orderNo || '-' }}</div>
        </div>
        <div>
          <div class="repair-detail-summary__label">状态</div>
          <div class="repair-detail-summary__value">
            {{ repairStatusMap[currentRepair.status]?.text || '未知状态' }}
          </div>
        </div>
        <div>
          <div class="repair-detail-summary__label">维修费用</div>
          <div class="repair-detail-summary__value">{{ currentRepair.cost ? `¥${currentRepair.cost}` : '-' }}</div>
        </div>
      </div>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="房源">{{ currentRepair.houseName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="租客">{{ currentRepair.userName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="报修标题" :span="2">{{ currentRepair.title || '-' }}</el-descriptions-item>
        <el-descriptions-item label="报修类型">{{ getRepairTypeText(currentRepair) }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ currentRepair.contactPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="方便时间" :span="2">{{ currentRepair.availableTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="问题描述" :span="2">{{ currentRepair.content || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="currentRepair.handleRemark" label="处理备注" :span="2">
          {{ currentRepair.handleRemark }}
        </el-descriptions-item>
        <el-descriptions-item v-if="currentRepair.costBearer" label="费用承担">
          {{ costBearerMap[currentRepair.costBearer] }}
        </el-descriptions-item>
        <el-descriptions-item label="报修时间">{{ formatDateTime(currentRepair.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ formatDateTime(currentRepair.completeTime) }}</el-descriptions-item>
      </el-descriptions>

      <template v-if="repairImages.length">
        <div class="section-title">故障图片</div>
        <div class="image-list">
          <el-image
            v-for="img in repairImages"
            :key="img"
            :src="img"
            :preview-src-list="repairImages"
            fit="cover"
            class="repair-image"
          />
        </div>
      </template>

      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getRepairPage } from '@/api/repair'
import { formatDateTime, repairStatusMap } from '@/utils/format'
import { useDict } from '@/hooks/useDict'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const router = useRouter()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const { getLabel } = useDict(['repair_type'])

const queryParams = reactive({
  orderNo: '',
  type: undefined,
  status: undefined,
  pageNo: 1,
  pageSize: 10
})

const costBearerMap = {
  1: '房东承担',
  2: '租客承担',
  3: '共同承担'
}

const detailDialogVisible = ref(false)
const currentRepair = ref({})

const overviewStats = computed(() => {
  const pending = tableData.value.filter((item) => item.status === 0)
  const processing = tableData.value.filter((item) => item.status === 1)
  const completed = tableData.value.filter((item) => item.status === 2)

  return {
    pending: pending.length,
    processing: processing.length,
    completed: completed.length
  }
})

const repairImages = computed(() => {
  if (!currentRepair.value?.images) return []
  return currentRepair.value.images.split(',').map((item) => item.trim()).filter(Boolean)
})

async function fetchData() {
  loading.value = true
  try {
    const res = await getRepairPage(queryParams)
    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取报修列表失败:', error)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

function handleReset() {
  queryParams.orderNo = ''
  queryParams.type = undefined
  queryParams.status = undefined
  queryParams.pageNo = 1
  fetchData()
}

function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

function getRepairTypeText(row) {
  if (!row) return '-'
  if (row.typeName) return row.typeName
  return getLabel('repair_type', row.type) || '-'
}

function handleViewDetail(row) {
  currentRepair.value = row
  detailDialogVisible.value = true
}

function handleViewHouse(houseId) {
  if (!houseId) return
  router.push({ name: 'HouseDetail', params: { id: houseId } })
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.repair-page {
  /* repair-page specific styles */
}

.entity-subtext,
.text-muted {
  font-size: 13px;
  color: var(--el-text-color-secondary);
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

.repair-detail-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.repair-detail-summary__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}

.repair-detail-summary__value {
  font-size: 18px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.image-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.repair-image {
  width: 120px;
  height: 120px;
  border-radius: var(--radius-md);
}
</style>
