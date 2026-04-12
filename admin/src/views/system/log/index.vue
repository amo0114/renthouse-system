<template>
  <div class="list-page-shell log-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">操作日志</h1>
        <p class="page-header__description">按模块、状态与时间范围回看后台操作轨迹，重点关注失败请求与高耗时动作。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <!-- 搜索表单 -->
    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="操作人">
        <el-input v-model="queryParams.username" placeholder="请输入操作人" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="操作模块">
        <el-input v-model="queryParams.module" placeholder="请输入模块" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item label="操作时间">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          format="YYYY-MM-DD"
          value-format="YYYY-MM-DD"
          style="width: 240px"
          @change="handleDateChange"
        />
      </el-form-item>
      <template #extra>
        <el-button type="danger" :icon="Delete" @click="handleClear">清空日志</el-button>
      </template>
    </SearchForm>

    <div class="summary-bar flex-shrink-0">
      <div class="summary-chip summary-chip--success">
        <span class="summary-chip__label">当前页成功</span>
        <span class="summary-chip__value">{{ overviewStats.successCount }}</span>
      </div>
      <div class="summary-chip summary-chip--danger">
        <span class="summary-chip__label">当前页失败</span>
        <span class="summary-chip__value">{{ overviewStats.failedCount }}</span>
      </div>
      <div class="summary-chip summary-chip--warning">
        <span class="summary-chip__label">当前页慢请求(>1s)</span>
        <span class="summary-chip__value">{{ overviewStats.slowCount }}</span>
      </div>
    </div>

    <!-- 表格 -->
    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="username" label="操作人" width="120" />
          <el-table-column prop="module" label="操作模块" width="120" />
          <el-table-column prop="operation" label="操作描述" min-width="180" show-overflow-tooltip />
          <el-table-column prop="method" label="请求方法" width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <el-tag size="small" :type="getMethodType(row.method)">
                {{ getMethodName(row.method) }}
              </el-tag>
              <span class="ml-5">{{ getMethodPath(row.method) }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="ip" label="IP地址" width="140" />
          <el-table-column prop="time" label="耗时" width="80" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.time > 1000 ? 'danger' : 'success'">
                {{ row.time }}ms
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
                {{ row.status === 1 ? '成功' : '失败' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="操作时间" width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" align="center" fixed="right">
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

    <!-- 详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="日志详情" width="700px" class="clean-dialog">
      <div class="detail-section">
        <div class="detail-row">
          <div class="detail-item">
            <div class="detail-label">操作人</div>
            <div class="detail-value font-medium">{{ currentLog.username }}</div>
          </div>
          <div class="detail-item">
            <div class="detail-label">状态</div>
            <div class="detail-value">
              <span class="status-dot" :class="currentLog.status === 1 ? 'dot-success' : 'dot-danger'"></span>
              {{ currentLog.status === 1 ? '成功' : '失败' }}
            </div>
          </div>
        </div>
        
        <div class="detail-row">
          <div class="detail-item">
            <div class="detail-label">操作模块</div>
            <div class="detail-value">{{ currentLog.module }}</div>
          </div>
          <div class="detail-item">
            <div class="detail-label">操作时间</div>
            <div class="detail-value">{{ formatDateTime(currentLog.createTime) }}</div>
          </div>
        </div>
        
        <div class="detail-row">
          <div class="detail-item full-width">
            <div class="detail-label">操作描述</div>
            <div class="detail-value">{{ currentLog.operation }}</div>
          </div>
        </div>
        
        <div class="detail-row">
          <div class="detail-item">
            <div class="detail-label">请求方法</div>
            <div class="detail-value code-text">{{ currentLog.method }}</div>
          </div>
          <div class="detail-item">
            <div class="detail-label">耗时</div>
            <div class="detail-value">{{ currentLog.time }}ms</div>
          </div>
        </div>
        
        <div class="detail-row">
          <div class="detail-item full-width">
            <div class="detail-label">IP与设备</div>
            <div class="detail-value text-secondary">{{ currentLog.ip }} · {{ currentLog.userAgent || '未知设备' }}</div>
          </div>
        </div>
      </div>
      
      <div class="code-section" v-if="currentLog.params">
        <div class="code-header">请求参数</div>
        <pre class="code-block">{{ formatJson(currentLog.params) }}</pre>
      </div>
      
      <div class="code-section" v-if="currentLog.result">
        <div class="code-header">返回结果</div>
        <pre class="code-block">{{ formatJson(currentLog.result) }}</pre>
      </div>
      
      <div class="code-section" v-if="currentLog.errorMsg">
        <div class="code-header text-danger">错误信息</div>
        <pre class="code-block error">{{ currentLog.errorMsg }}</pre>
      </div>
    </el-dialog>

    <!-- 清空确认对话框 -->
    <el-dialog v-model="clearDialogVisible" title="清空日志" width="400px">
      <el-form :model="clearForm" label-width="100px">
        <el-form-item label="保留天数">
          <el-input-number v-model="clearForm.days" :min="0" :max="365" />
          <span class="ml-10 text-muted">天前的日志将被清空（0表示全部清空）</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="clearDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="clearLoading" @click="confirmClear">
          确认清空
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import { getLogPage, clearLog } from '@/api/log'
import { formatDateTime } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const dateRange = ref([])
const queryParams = reactive({
  username: '',
  module: '',
  status: undefined,
  startTime: '',
  endTime: '',
  pageNo: 1,
  pageSize: 10
})

// 详情弹窗
const detailDialogVisible = ref(false)
const currentLog = ref({})

// 清空弹窗
const clearDialogVisible = ref(false)
const clearLoading = ref(false)
const clearForm = reactive({
  days: 30
})

const overviewStats = computed(() => {
  const successCount = tableData.value.filter((item) => item.status === 1).length
  const failedCount = tableData.value.filter((item) => item.status === 0).length
  const slowCount = tableData.value.filter((item) => Number(item.time) > 1000).length

  return {
    successCount,
    failedCount,
    slowCount
  }
})

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getLogPage(queryParams)
    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取日志列表失败:', error)
  } finally {
    loading.value = false
  }
}

// 日期范围变化
function handleDateChange(val) {
  if (val) {
    queryParams.startTime = val[0]
    queryParams.endTime = val[1]
  } else {
    queryParams.startTime = ''
    queryParams.endTime = ''
  }
}

// 搜索
function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

// 重置
function handleReset() {
  dateRange.value = []
  queryParams.username = ''
  queryParams.module = ''
  queryParams.status = undefined
  queryParams.startTime = ''
  queryParams.endTime = ''
  queryParams.pageNo = 1
  fetchData()
}

// 分页
function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

// 查看详情
function handleViewDetail(row) {
  currentLog.value = row
  detailDialogVisible.value = true
}

// 获取请求方法类型
function getMethodType(method) {
  if (!method) return 'info'
  if (method.includes('GET')) return 'success'
  if (method.includes('POST')) return 'primary'
  if (method.includes('PUT')) return 'warning'
  if (method.includes('DELETE')) return 'danger'
  return 'info'
}

// 获取请求方法名
function getMethodName(method) {
  if (!method) return '-'
  const match = method.match(/^(GET|POST|PUT|DELETE|PATCH)/)
  return match ? match[1] : '-'
}

// 获取请求路径
function getMethodPath(method) {
  if (!method) return ''
  return method.replace(/^(GET|POST|PUT|DELETE|PATCH)\s*/, '')
}

// 格式化JSON
function formatJson(str) {
  if (!str) return ''
  try {
    const obj = typeof str === 'string' ? JSON.parse(str) : str
    return JSON.stringify(obj, null, 2)
  } catch {
    return str
  }
}

// 清空日志
function handleClear() {
  clearForm.days = 30
  clearDialogVisible.value = true
}

// 确认清空
async function confirmClear() {
  try {
    await ElMessageBox.confirm(
      `确定要清空${clearForm.days === 0 ? '全部' : clearForm.days + '天前的'}日志吗？此操作不可逆！`,
      '警告',
      { type: 'warning' }
    )
  } catch { return }
  
  clearLoading.value = true
  try {
    await clearLog({ days: clearForm.days })
    ElMessage.success('清空成功')
    clearDialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error('清空失败:', error)
  } finally {
    clearLoading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.log-page {
  /* log-page specific overrides if needed */
}

.ml-5 {
  margin-left: 5px;
}

.ml-10 {
  margin-left: 10px;
}

.text-muted {
  color: #909399;
  font-size: 12px;
}

.detail-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--border-subtle);
  margin-bottom: 20px;
}

.detail-row {
  display: flex;
  gap: 24px;
}

.detail-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6px;
  
  &.full-width {
    flex: none;
    width: 100%;
  }
}

.detail-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.detail-value {
  font-size: 14px;
  color: var(--text-primary);
  line-height: 1.5;
  display: flex;
  align-items: center;
  gap: 6px;
}

.font-medium { font-weight: 500; }
.text-secondary { color: var(--text-secondary); }
.text-danger { color: var(--accent-danger) !important; }

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  &.dot-success { background-color: var(--accent-success); box-shadow: 0 0 0 2px rgba(22, 163, 74, 0.2); }
  &.dot-danger { background-color: var(--accent-danger); box-shadow: 0 0 0 2px rgba(220, 38, 38, 0.2); }
}

.code-text {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 13px;
  background: var(--bg-base);
  padding: 2px 6px;
  border-radius: 4px;
  border: 1px solid var(--border-subtle);
}

.code-section {
  margin-bottom: 20px;
  
  .code-header {
    font-size: 13px;
    font-weight: 500;
    color: var(--text-primary);
    margin-bottom: 8px;
  }
}

.code-block {
  margin: 0;
  background-color: var(--bg-base);
  border: 1px solid var(--border-subtle);
  border-radius: var(--radius-tag);
  padding: 12px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  line-height: 1.6;
  max-height: 300px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
  color: var(--text-primary);
  
  &.error {
    background-color: rgba(220, 38, 38, 0.05);
    border-color: rgba(220, 38, 38, 0.2);
    color: var(--accent-danger);
  }
}

:deep(.clean-dialog) {
  .el-dialog__header {
    border-bottom: none;
    padding-bottom: 0;
  }
  .el-dialog__body {
    padding-top: 16px;
  }
}
</style>
