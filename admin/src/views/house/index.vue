<template>
  <div class="list-page-shell house-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">房源审核与管理</h1>
        <p class="page-header__description">
          <span class="highlight-text">待审核 {{ pendingCount }} 套</span>
          <span class="divider">|</span> 共计 {{ total }} 套房源
        </p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <!-- 紧凑搜索表单 -->
    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item>
        <el-input
          v-model="queryParams.keyword"
          placeholder="房源标题 / 地址"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </el-form-item>
      <el-form-item>
        <DictSelect
          code="house_status"
          v-model="queryParams.status"
          placeholder="全部状态"
          style="width: 120px"
          clearable
        />
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-shell">
      <div class="table-shell__body">
        <el-table
          v-loading="loading"
          :data="tableData"
          stripe
          height="100%"
          row-key="id"
        >
        <!-- 第一列做核心识别信息: 图片 + 标题 + 地址 -->
        <el-table-column label="房源信息" min-width="320">
          <template #default="{ row }">
            <div class="core-info">
              <el-image
                v-if="row.coverUrl"
                :src="row.coverUrl"
                fit="cover"
                class="core-img"
              >
                <template #error>
                  <div class="image-slot"><el-icon><Picture /></el-icon></div>
                </template>
              </el-image>
              <div v-else class="core-img image-slot"><el-icon><Picture /></el-icon></div>
              
              <div class="core-text">
                <div class="title">{{ row.title || '-' }}</div>
                <div class="sub-text">{{ row.city || '' }}{{ row.district || '' }} {{ row.address || '' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="rent" label="租金 / 面积" width="140">
          <template #default="{ row }">
            <div class="title">¥{{ row.rent || '-' }}/月</div>
            <div class="sub-text">{{ row.area }}㎡ · {{ row.roomNum }}室{{ row.hallNum }}厅</div>
          </template>
        </el-table-column>

        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }">
            <div class="status-cell">
              <span class="status-dot" :class="getStatusDotClass(row)"></span>
              {{ getStatusText(row) }}
              <el-tooltip v-if="row.status === 3 && row.offlineReason" :content="row.offlineReason" placement="top">
                <el-icon class="ml-1 text-tertiary"><InfoFilled /></el-icon>
              </el-tooltip>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="landlordName" label="发布人" width="140">
          <template #default="{ row }">
            <div class="title">{{ row.landlordName || '-' }}</div>
            <div class="sub-text">{{ row.landlordPhone }}</div>
          </template>
        </el-table-column>

        <el-table-column prop="createTime" label="时间" width="160">
          <template #default="{ row }">
            <div class="title">{{ formatDateTime(row.createTime).split(' ')[0] }}</div>
            <div class="sub-text">{{ formatDateTime(row.createTime).split(' ')[1] || '' }}</div>
          </template>
        </el-table-column>

        <!-- 操作按钮数量控制在 2 个以内，其他进更多菜单 -->
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row, $index }">
            <div class="actions">
              <!-- 待审核：主操作 -->
              <template v-if="row.status === 0">
                <el-button link type="primary" :loading="isRowBusy(row.id)" @click="handleAuditPass(row)">通过</el-button>
                <el-button link type="danger" :loading="isRowBusy(row.id)" @click="openReject(row)">拒绝</el-button>
              </template>
              
              <!-- 非待审核 -->
              <template v-else>
                <el-button link type="primary" @click="handleDetail(row)">查看</el-button>
                <el-dropdown trigger="click" @command="(cmd) => handleCommand(cmd, row, $index)">
                  <el-button link type="primary">
                    <el-icon><MoreFilled /></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item v-if="row.status === 1" command="offline">下架</el-dropdown-item>
                      <el-dropdown-item command="delete" class="text-danger">删除</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </template>
            </div>
          </template>
        </el-table-column>

        <template #empty>
          <div class="empty-state">
            <el-icon :size="48"><Document /></el-icon>
            <div class="empty-title">暂无符合条件的房源</div>
            <div class="empty-sub">您可以调整筛选条件，或者检查房源状态。</div>
          </div>
        </template>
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

    <!-- 对话框 -->
    <el-dialog v-model="rejectDialogVisible" title="拒绝原因" width="420px">
      <el-input v-model="rejectRemark" type="textarea" :rows="3" placeholder="请输入拒绝原因" />
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="confirmReject">确认</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="offlineDialogVisible" title="下架原因" width="420px">
      <el-input v-model="offlineReason" type="textarea" :rows="3" placeholder="请输入下架原因" />
      <template #footer>
        <el-button @click="offlineDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="offlineSubmitLoading" @click="confirmOffline">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { InfoFilled, Picture, Search, MoreFilled, Document } from '@element-plus/icons-vue'
import { getHousePage, auditHouse, deleteHouse, offlineHouse } from '@/api/house'
import { formatDateTime } from '@/utils/format'
import { useDict } from '@/hooks/useDict'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const { dictMap, getLabel } = useDict(['house_status'])
const router = useRouter()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const pendingCount = computed(() => tableData.value.filter(i => i.status === 0).length)

const rowBusyMap = ref(new Map())
function setRowBusy(id, busy) { busy ? rowBusyMap.value.set(id, true) : rowBusyMap.value.delete(id) }
function isRowBusy(id) { return rowBusyMap.value.has(id) }

const queryParams = reactive({ keyword: '', status: undefined, pageNo: 1, pageSize: 10 })

const rejectDialogVisible = ref(false)
const rejectRemark = ref('')
const submitLoading = ref(false)
const currentRow = ref(null)

const offlineDialogVisible = ref(false)
const offlineReason = ref('')
const offlineSubmitLoading = ref(false)
const offlineRow = ref(null)

async function fetchData() {
  loading.value = true
  try {
    const res = await getHousePage({ ...queryParams })
    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    ElMessage.error('获取房源列表失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() { queryParams.pageNo = 1; fetchData() }
function handleReset() {
  queryParams.keyword = ''
  queryParams.status = undefined
  queryParams.pageNo = 1
  fetchData()
}
function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

function getStatusDotClass(status) {
  if (typeof status === 'object') {
    if (status.status === 0) return 'dot-warning'
    if (status.status === 1) return 'dot-success'
    if (status.status === 2) return 'dot-primary'
    if (status.status === 3 && status.auditRemark) return 'dot-danger'
    return 'dot-disabled'
  }
  if (status === 0) return 'dot-warning'
  if (status === 1) return 'dot-success'
  if (status === 2) return 'dot-primary'
  return 'dot-disabled'
}

function getStatusText(row) {
  if (row.status === 3) {
    if (row.auditRemark) return '审核拒绝'
    if (row.offlineReason) return '已下架'
  }
  return getLabel('house_status', row.status)
}

function handleDetail(row) { router.push(`/house/detail/${row.id}`) }
function handleCommand(command, row, rowIndex) {
  if (command === 'offline') openOffline(row)
  if (command === 'delete') handleDelete(row, rowIndex)
}

async function handleAuditPass(row) {
  try {
    await ElMessageBox.confirm('确定要通过该房源吗？', '提示', { type: 'warning' })
  } catch { return }
  setRowBusy(row.id, true)
  try {
    await auditHouse(row.id, { status: 1 })
    row.status = 1
    ElMessage.success('审核通过')
  } catch (e) {
    ElMessage.error('操作失败')
  } finally {
    setRowBusy(row.id, false)
  }
}

function openReject(row) {
  currentRow.value = row
  rejectRemark.value = ''
  rejectDialogVisible.value = true
}

async function confirmReject() {
  if (!rejectRemark.value.trim()) return ElMessage.warning('请输入拒绝原因')
  submitLoading.value = true
  try {
    await auditHouse(currentRow.value.id, { status: 3, auditRemark: rejectRemark.value })
    currentRow.value.status = 3
    ElMessage.success('已拒绝')
    rejectDialogVisible.value = false
  } finally { submitLoading.value = false }
}

function openOffline(row) {
  offlineRow.value = row
  offlineReason.value = ''
  offlineDialogVisible.value = true
}

async function confirmOffline() {
  if (!offlineReason.value.trim()) return ElMessage.warning('请输入下架原因')
  offlineSubmitLoading.value = true
  try {
    await offlineHouse(offlineRow.value.id, { offlineReason: offlineReason.value })
    offlineRow.value.status = 3
    ElMessage.success('下架成功')
    offlineDialogVisible.value = false
  } finally { offlineSubmitLoading.value = false }
}

async function handleDelete(row, rowIndex) {
  try {
    await ElMessageBox.confirm('确定要删除吗？不可恢复！', '警告', { type: 'warning', confirmButtonText: '删除' })
  } catch { return }
  setRowBusy(row.id, true)
  try {
    await deleteHouse(row.id)
    tableData.value.splice(rowIndex, 1)
    total.value = Math.max(0, total.value - 1)
    if (tableData.value.length === 0 && queryParams.pageNo > 1) {
      queryParams.pageNo -= 1
      fetchData()
    }
  } finally { setRowBusy(row.id, false) }
}

onMounted(() => fetchData())
</script>

<style lang="scss" scoped>
.house-page {
  display: flex;
  flex-direction: column;
}

.highlight-text {
  color: var(--accent-warning);
  font-weight: 500;
}
.divider {
  margin: 0 8px;
  color: var(--border-strong);
}

/* 核心识别信息 */
.core-info {
  display: flex;
  align-items: center;
  gap: 12px;
}
.core-img {
  width: 60px;
  height: 44px;
  border-radius: 6px;
  flex-shrink: 0;
  background: var(--bg-base);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-tertiary);
}
.core-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

/* 通用文本 */
.title {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-primary);
}
.sub-text {
  font-size: 12px;
  color: var(--text-secondary);
}

/* 状态样式 */
.status-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--text-primary);
}
.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  &.dot-warning { background-color: var(--accent-warning); box-shadow: 0 0 0 2px rgba(245, 158, 11, 0.2); }
  &.dot-success { background-color: var(--accent-success); box-shadow: 0 0 0 2px rgba(22, 163, 74, 0.2); }
  &.dot-primary { background-color: var(--accent-primary); }
  &.dot-disabled { background-color: var(--text-tertiary); }
  &.dot-danger { background-color: var(--accent-danger); box-shadow: 0 0 0 2px rgba(220, 38, 38, 0.2); }
}

.text-danger {
  color: var(--accent-danger) !important;
}
.text-tertiary {
  color: var(--text-tertiary);
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.empty-state {
  padding: 60px 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  color: var(--text-tertiary);
  
  .empty-title {
    font-size: 14px;
    font-weight: 500;
    color: var(--text-secondary);
  }
  .empty-sub {
    font-size: 13px;
  }
}
</style>
