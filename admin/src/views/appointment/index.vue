<template>
  <div class="list-page-shell appointment-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">预约管理</h1>
        <p class="page-header__description">集中查看带看预约、联系方式与履约状态，优先跟进待确认和临近到访的预约记录。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="预约编号">
        <el-input v-model="queryParams.appointNo" placeholder="请输入预约编号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="预约日期">
        <el-date-picker
          v-model="queryParams.appointDate"
          type="date"
          placeholder="选择日期"
          format="YYYY-MM-DD"
          value-format="YYYY-MM-DD"
          style="width: 150px"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="待确认" :value="0" />
          <el-option label="已确认" :value="1" />
          <el-option label="已取消" :value="2" />
          <el-option label="已完成" :value="3" />
          <el-option label="已爽约" :value="4" />
        </el-select>
      </el-form-item>
      <el-form-item label="联系电话">
        <el-input v-model="queryParams.contactPhone" placeholder="请输入预约人手机号" clearable style="width: 160px" />
      </el-form-item>
    </SearchForm>

    <div class="summary-bar flex-shrink-0">
      <div class="summary-chip summary-chip--warning">
        <span class="summary-chip__label">当前页待确认</span>
        <span class="summary-chip__value">{{ overviewStats.pending }}</span>
      </div>
      <div class="summary-chip summary-chip--primary">
        <span class="summary-chip__label">当前页已确认</span>
        <span class="summary-chip__value">{{ overviewStats.confirmed }}</span>
      </div>
      <div class="summary-chip summary-chip--danger">
        <span class="summary-chip__label">当前页异常预约</span>
        <span class="summary-chip__value">{{ overviewStats.abnormal }}</span>
      </div>
    </div>

    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="appointNo" label="预约编号" width="180" show-overflow-tooltip />
          <el-table-column label="房源信息" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="entity-title-row">
                <span>{{ row.houseTitle || row.houseName || '未命名房源' }}</span>
                <span v-if="row.houseId" class="entity-badge">ID {{ row.houseId }}</span>
              </div>
              <div class="entity-subtext">{{ row.houseAddress || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="预约人" width="180">
            <template #default="{ row }">
              <div>{{ row.contactName || '-' }}</div>
              <div class="entity-subtext">{{ row.contactPhone || '未提供联系电话' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="预约安排" width="180">
            <template #default="{ row }">
              <div>{{ formatDate(row.appointDate) }}</div>
              <div class="entity-subtext">{{ row.appointTime || '未指定时段' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="appointmentStatusMap[row.status]?.type">
                {{ appointmentStatusMap[row.status]?.text || '未知状态' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="170">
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

    <el-dialog v-model="detailDialogVisible" title="预约详情" width="620px">
      <div class="appointment-detail-summary">
        <div>
          <div class="appointment-detail-summary__label">预约编号</div>
          <div class="appointment-detail-summary__value">{{ currentAppointment.appointNo || '-' }}</div>
        </div>
        <div>
          <div class="appointment-detail-summary__label">当前状态</div>
          <div class="appointment-detail-summary__value">
            {{ appointmentStatusMap[currentAppointment.status]?.text || '未知状态' }}
          </div>
        </div>
        <div>
          <div class="appointment-detail-summary__label">到访时间</div>
          <div class="appointment-detail-summary__value">{{ appointmentTimeText }}</div>
        </div>
      </div>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="房源" :span="2">
          {{ currentAppointment.houseTitle || currentAppointment.houseName || currentAppointment.houseAddress || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="房源地址" :span="2">
          {{ currentAppointment.houseAddress || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="预约人">{{ currentAppointment.contactName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ currentAppointment.contactPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="预约日期">{{ formatDate(currentAppointment.appointDate) }}</el-descriptions-item>
        <el-descriptions-item label="预约时段">{{ currentAppointment.appointTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="留言" :span="2">{{ currentAppointment.message || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="currentAppointment.cancelReason" label="取消原因" :span="2">
          {{ currentAppointment.cancelReason }}
        </el-descriptions-item>
        <el-descriptions-item v-if="currentAppointment.cancelBy" label="取消方">
          {{ currentAppointment.cancelBy === 1 ? '租客' : '房东' }}
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatDateTime(currentAppointment.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ formatDateTime(currentAppointment.completeTime) }}</el-descriptions-item>
      </el-descriptions>

      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { getAppointmentPage } from '@/api/appointment'
import { formatDate, formatDateTime, appointmentStatusMap } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  appointNo: '',
  appointDate: '',
  status: undefined,
  houseId: undefined,
  landlordId: undefined,
  contactPhone: '',
  pageNo: 1,
  pageSize: 10
})

const detailDialogVisible = ref(false)
const currentAppointment = ref({})

const overviewStats = computed(() => {
  const pending = tableData.value.filter((item) => item.status === 0)
  const confirmed = tableData.value.filter((item) => item.status === 1)
  const abnormal = tableData.value.filter((item) => item.status === 2 || item.status === 4)

  return {
    pending: pending.length,
    confirmed: confirmed.length,
    abnormal: abnormal.length
  }
})

const appointmentTimeText = computed(() => {
  if (!currentAppointment.value) return '-'
  const dateText = formatDate(currentAppointment.value.appointDate)
  const timeText = currentAppointment.value.appointTime || ''
  return [dateText !== '-' ? dateText : '', timeText].filter(Boolean).join(' ') || '-'
})

async function fetchData() {
  loading.value = true
  try {
    const res = await getAppointmentPage(queryParams)
    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取预约列表失败:', error)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

function handleReset() {
  queryParams.appointNo = ''
  queryParams.appointDate = ''
  queryParams.status = undefined
  queryParams.houseId = undefined
  queryParams.landlordId = undefined
  queryParams.contactPhone = ''
  queryParams.pageNo = 1
  fetchData()
}

function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

function handleViewDetail(row) {
  currentAppointment.value = row
  detailDialogVisible.value = true
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.appointment-page {
  /* appointment-page specific styles */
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

.appointment-detail-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.appointment-detail-summary__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}

.appointment-detail-summary__value {
  font-size: 18px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}
</style>
