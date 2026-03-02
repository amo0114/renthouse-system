<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input
          v-model="queryParams.keyword"
          placeholder="房源标题/地址/小区"
          clearable
          style="width: 220px"
          @keyup.enter="handleSearch"
        />
      </el-form-item>
      <el-form-item label="状态">
        <DictSelect
          code="house_status"
          v-model="queryParams.status"
          placeholder="请选择"
          style="width: 140px"
          clearable
        />
      </el-form-item>

      <template #right>
        <div class="toolbar">
          <el-button :loading="loading" @click="fetchData">刷新</el-button>
        </div>
      </template>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table
        v-loading="loading"
        :data="tableData"
        border
        stripe
        row-key="id"
        :cell-style="{ verticalAlign: 'middle' }"
        @sort-change="handleSortChange"
      >
        <el-table-column type="index" label="序号" width="60" align="center" />

        <el-table-column label="封面图" width="120" align="center">
          <template #default="{ row }">
            <el-image
              v-if="row.coverUrl"
              :src="row.coverUrl"
              :preview-src-list="[row.coverUrl]"
              :preview-teleported="true"
              fit="cover"
              style="width: 80px; height: 60px; border-radius: 6px"
              :preview-disabled="!row.coverUrl"
            >
              <template #error>
                <div class="image-slot">
                  <el-icon><Picture /></el-icon>
                </div>
              </template>
            </el-image>
            <div v-else class="image-slot">
              <el-icon><Picture /></el-icon>
            </div>
          </template>
        </el-table-column>

        <!-- 标题 + 地址合并展示 -->
        <el-table-column prop="title" label="房源标题" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="title-line">{{ row.title || '-' }}</div>
            <div class="sub-line">
              {{ (row.city || '') + (row.district || '') }}
              <span v-if="row.address"> {{ row.address }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="roomType" label="房型" width="120" align="center">
          <template #default="{ row }">
            {{ row.roomNum }}室{{ row.hallNum }}厅{{ row.toiletNum }}卫
          </template>
        </el-table-column>

        <el-table-column prop="area" label="面积" width="100" align="center" sortable="custom">
          <template #default="{ row }">{{ row.area }}㎡</template>
        </el-table-column>

        <el-table-column prop="rent" label="月租金" width="130" align="center" sortable="custom">
          <template #default="{ row }">
            <span class="price-text">¥{{ typeof row.rent === 'number' ? row.rent.toLocaleString() : '-' }}</span>
          </template>
        </el-table-column>

        <!-- 状态：彻底修复“高度被遮挡/换行” + tooltip -->
        <el-table-column prop="status" label="状态" width="140" align="center" class-name="status-col">
          <template #default="{ row }">
            <el-tooltip
              v-if="row.status === 3 && (row.offlineReason || row.auditRemark)"
              :teleported="true"
              :content="row.offlineReason ? '下架原因：' + row.offlineReason : '拒绝原因：' + row.auditRemark"
              placement="top"
            >
              <el-tag
                class="status-tag"
                :type="dictMap['house_status']?.find((i) => i.value == row.status)?.style || ''"
              >
                <span class="status-text">{{ getLabel('house_status', row.status) }}</span>
                <el-icon class="status-icon"><InfoFilled /></el-icon>
              </el-tag>
            </el-tooltip>

            <el-tag
              v-else
              class="status-tag"
              :type="dictMap['house_status']?.find((i) => i.value == row.status)?.style || ''"
            >
              <span class="status-text">{{ getLabel('house_status', row.status) }}</span>
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="landlordName" label="发布人" width="140" align="center">
          <template #default="{ row }">
            <div>{{ row.landlordName || '-' }}</div>
            <div v-if="row.landlordPhone" class="sub-line">{{ row.landlordPhone }}</div>
          </template>
        </el-table-column>

        <el-table-column prop="viewCount" label="浏览量" width="100" align="center" sortable="custom" />

        <el-table-column prop="createTime" label="发布时间" width="180" align="center" sortable="custom">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>

        <!-- 操作：主按钮 + 更多下拉（删除放里面） -->
        <el-table-column label="操作" width="210" align="center" fixed="right">
          <template #default="{ row, $index }">
            <el-button link type="primary" @click="handleDetail(row)">查看</el-button>

            <!-- 待审核：主操作 -->
            <template v-if="row.status === 0">
              <el-button link type="success" :loading="isRowBusy(row.id)" @click="handleAuditPass(row)">
                通过
              </el-button>
              <el-button link type="danger" :loading="isRowBusy(row.id)" @click="openReject(row)">
                拒绝
              </el-button>
            </template>

            <!-- 非待审核：更多操作 -->
            <el-dropdown
              v-else
              trigger="click"
              @command="(cmd) => handleCommand(cmd, row, $index)"
            >
              <el-button link type="primary">
                更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
              </el-button>

              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="row.status === 1" command="offline" class="warn-item">
                    下架
                  </el-dropdown-item>

                  <el-dropdown-item command="delete" class="danger-item">
                    删除
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>

        <template #empty>
          <div class="empty-wrap">
            <div class="empty-title">暂无数据</div>
            <div class="empty-sub">试试调整筛选条件，或点击“刷新”重新加载。</div>
          </div>
        </template>
      </el-table>

      <Pagination
        :total="total"
        :page="queryParams.pageNo"
        :limit="queryParams.pageSize"
        @pagination="handlePagination"
      />
    </div>

    <!-- 拒绝原因对话框 -->
    <el-dialog v-model="rejectDialogVisible" title="拒绝原因" width="420px" :close-on-click-modal="false">
      <el-input
        v-model="rejectRemark"
        type="textarea"
        :rows="4"
        placeholder="请输入拒绝原因"
        maxlength="200"
        show-word-limit
      />
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="confirmReject">确认拒绝</el-button>
      </template>
    </el-dialog>

    <!-- 下架原因对话框 -->
    <el-dialog v-model="offlineDialogVisible" title="下架原因" width="420px" :close-on-click-modal="false">
      <el-input
        v-model="offlineReason"
        type="textarea"
        :rows="4"
        placeholder="请输入下架原因"
        maxlength="200"
        show-word-limit
      />
      <template #footer>
        <el-button @click="offlineDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="offlineSubmitLoading" @click="confirmOffline">确认下架</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { InfoFilled, ArrowDown, Picture } from '@element-plus/icons-vue'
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

/**
 * 行级忙碌态：避免用户连点导致并发提交
 */
const rowBusyMap = ref(new Map())
function setRowBusy(id, busy) {
  const m = rowBusyMap.value
  if (busy) m.set(id, true)
  else m.delete(id)
}
function isRowBusy(id) {
  return rowBusyMap.value.has(id)
}

const queryParams = reactive({
  keyword: '',
  status: undefined,
  pageNo: 1,
  pageSize: 10,
  sortField: undefined,
  sortOrder: undefined
})

// 拒绝相关
const rejectDialogVisible = ref(false)
const rejectRemark = ref('')
const submitLoading = ref(false)
const currentRow = ref(null)

// 下架相关
const offlineDialogVisible = ref(false)
const offlineReason = ref('')
const offlineSubmitLoading = ref(false)
const offlineRow = ref(null)

/** 拉取列表 */
async function fetchData() {
  loading.value = true
  try {
    const res = await getHousePage({ ...queryParams })
    tableData.value = res.data?.records || []
    // 确保total是数字类型（后端可能返回字符串）
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取房源列表失败:', error)
    ElMessage.error('获取房源列表失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

/** 搜索 */
function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

/** 重置：必须清空筛选 + 排序 */
function handleReset() {
  queryParams.keyword = ''
  queryParams.status = undefined
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  queryParams.sortField = undefined
  queryParams.sortOrder = undefined
  fetchData()
}

/** 分页 */
function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

/** 排序（服务端排序/如果后端不支持可先忽略 sortField/sortOrder） */
function handleSortChange({ prop, order }) {
  if (!order) {
    queryParams.sortField = undefined
    queryParams.sortOrder = undefined
  } else {
    queryParams.sortField = prop
    queryParams.sortOrder = order === 'ascending' ? 'asc' : 'desc'
  }
  queryParams.pageNo = 1
  fetchData()
}

/** 详情 */
function handleDetail(row) {
  router.push(`/house/detail/${row.id}`)
}

/** 操作下拉 */
function handleCommand(command, row, rowIndex) {
  if (command === 'offline') openOffline(row)
  if (command === 'delete') handleDelete(row, rowIndex)
}

/** 审核：通过（乐观更新 + 回滚） */
async function handleAuditPass(row) {
  await ElMessageBox.confirm('确定要通过该房源吗？', '提示', { type: 'warning' })

  const prev = { status: row.status, auditRemark: row.auditRemark }
  setRowBusy(row.id, true)

  try {
    await auditHouse(row.id, { status: 1 })
    row.status = 1
    row.auditRemark = ''
    ElMessage.success('审核通过')
  } catch (e) {
    row.status = prev.status
    row.auditRemark = prev.auditRemark
    console.error('审核失败:', e)
    ElMessage.error('操作失败，请重试')
  } finally {
    setRowBusy(row.id, false)
  }
}

/** 打开拒绝弹窗 */
function openReject(row) {
  currentRow.value = row
  rejectRemark.value = ''
  rejectDialogVisible.value = true
}

/** 确认拒绝（乐观更新 + 回滚） */
async function confirmReject() {
  if (!rejectRemark.value.trim()) {
    ElMessage.warning('请输入拒绝原因')
    return
  }

  const row = currentRow.value
  if (!row) return

  const prev = { status: row.status, auditRemark: row.auditRemark }
  submitLoading.value = true
  setRowBusy(row.id, true)

  try {
    await auditHouse(row.id, { status: 3, auditRemark: rejectRemark.value })
    row.status = 3
    row.auditRemark = rejectRemark.value
    row.offlineReason = ''
    ElMessage.success('已拒绝')
    rejectDialogVisible.value = false
  } catch (e) {
    row.status = prev.status
    row.auditRemark = prev.auditRemark
    console.error('拒绝失败:', e)
    ElMessage.error('操作失败，请重试')
  } finally {
    submitLoading.value = false
    setRowBusy(row.id, false)
  }
}

/** 打开下架弹窗 */
function openOffline(row) {
  offlineRow.value = row
  offlineReason.value = ''
  offlineDialogVisible.value = true
}

/** 确认下架（乐观更新 + 回滚） */
async function confirmOffline() {
  if (!offlineReason.value.trim()) {
    ElMessage.warning('请输入下架原因')
    return
  }

  const row = offlineRow.value
  if (!row) return

  const prev = { status: row.status, offlineReason: row.offlineReason }
  offlineSubmitLoading.value = true
  setRowBusy(row.id, true)

  try {
    await offlineHouse(row.id, { offlineReason: offlineReason.value })
    row.status = 3
    row.offlineReason = offlineReason.value
    row.auditRemark = ''
    ElMessage.success('下架成功')
    offlineDialogVisible.value = false
  } catch (e) {
    row.status = prev.status
    row.offlineReason = prev.offlineReason
    console.error('下架失败:', e)
    ElMessage.error('操作失败，请重试')
  } finally {
    offlineSubmitLoading.value = false
    setRowBusy(row.id, false)
  }
}

/** 删除（更安全：在更多里；本地移除 + 翻页兜底） */
async function handleDelete(row, rowIndex) {
  await ElMessageBox.confirm('确定要删除该房源吗？此操作不可恢复！', '警告', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })

  setRowBusy(row.id, true)
  try {
    await deleteHouse(row.id)
    ElMessage.success('删除成功')

    // 本地移除
    tableData.value.splice(rowIndex, 1)
    total.value = Math.max(0, total.value - 1)

    // 如果本页删空且不是第一页，自动回上一页重新拉，避免空页
    if (tableData.value.length === 0 && queryParams.pageNo > 1) {
      queryParams.pageNo -= 1
      fetchData()
    }
  } catch (e) {
    console.error('删除失败:', e)
    ElMessage.error('删除失败，请重试')
  } finally {
    setRowBusy(row.id, false)
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.toolbar {
  display: flex;
  gap: 8px;
  align-items: center;
}

.title-line {
  font-weight: 600;
}

.sub-line {
  color: #909399;
  font-size: 12px;
  margin-top: 2px;
  line-height: 16px;
}

.price-text {
  font-weight: 600;
}

.image-slot {
  display: flex;
  justify-content: center;
  align-items: center;
  width: 80px;
  height: 60px;
  border-radius: 6px;
  background: #f5f7fa;
  color: #909399;
  font-size: 18px;
  margin: 0 auto;
}

/* ✅ 状态列：彻底解决“已下架高度被遮挡/换行” */
:deep(.status-col .cell) {
  padding-top: 6px;
  padding-bottom: 6px;
  overflow: visible;
  white-space: nowrap; /* 禁止换行导致撑高/截断 */
  line-height: 20px; /* 给 cell 一个稳定行高 */
}

.status-tag {
  display: inline-flex;
  align-items: center;
  max-width: 100%;
  white-space: nowrap; /* tag 内也不换行 */
  line-height: 20px; /* tag 稳定高度 */
}

.status-text {
  max-width: 70px; /* 触发省略号的关键，避免“已下架”换行 */
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status-icon {
  margin-left: 4px;
  flex: 0 0 auto;
}

.empty-wrap {
  padding: 24px 0;
  text-align: center;
  color: #909399;
}
.empty-title {
  font-weight: 600;
  color: #606266;
  margin-bottom: 4px;
}
.empty-sub {
  font-size: 12px;
}
:deep(.warn-item) {
  color: #e6a23c !important;
}
:deep(.danger-item) {
  color: #f56c6c !important;
}
</style>
