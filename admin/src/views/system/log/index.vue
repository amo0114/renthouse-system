<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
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

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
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

      <Pagination
        :total="total"
        :page="queryParams.pageNo"
        :limit="queryParams.pageSize"
        @pagination="handlePagination"
      />
    </div>

    <!-- 详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="日志详情" width="700px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="操作人">{{ currentLog.username }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="currentLog.status === 1 ? 'success' : 'danger'">
            {{ currentLog.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="操作模块">{{ currentLog.module }}</el-descriptions-item>
        <el-descriptions-item label="操作描述">{{ currentLog.operation }}</el-descriptions-item>
        <el-descriptions-item label="请求方法" :span="2">{{ currentLog.method }}</el-descriptions-item>
        <el-descriptions-item label="IP地址">{{ currentLog.ip }}</el-descriptions-item>
        <el-descriptions-item label="耗时">{{ currentLog.time }}ms</el-descriptions-item>
        <el-descriptions-item label="操作时间" :span="2">
          {{ formatDateTime(currentLog.createTime) }}
        </el-descriptions-item>
        <el-descriptions-item label="User-Agent" :span="2">
          {{ currentLog.userAgent || '-' }}
        </el-descriptions-item>
      </el-descriptions>
      
      <template v-if="currentLog.params">
        <div class="section-title">请求参数</div>
        <pre class="code-block">{{ formatJson(currentLog.params) }}</pre>
      </template>
      
      <template v-if="currentLog.result">
        <div class="section-title">返回结果</div>
        <pre class="code-block">{{ formatJson(currentLog.result) }}</pre>
      </template>
      
      <template v-if="currentLog.errorMsg">
        <div class="section-title">错误信息</div>
        <pre class="code-block error">{{ currentLog.errorMsg }}</pre>
      </template>
      
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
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
import { ref, reactive, onMounted } from 'vue'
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

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getLogPage(queryParams)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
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
  await ElMessageBox.confirm(
    `确定要清空${clearForm.days === 0 ? '全部' : clearForm.days + '天前的'}日志吗？此操作不可逆！`,
    '警告',
    { type: 'warning' }
  )
  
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

.section-title {
  font-size: 14px;
  font-weight: bold;
  margin: 20px 0 10px;
  padding-left: 10px;
  border-left: 3px solid #409eff;
}

.code-block {
  background-color: #f5f7fa;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  padding: 15px;
  font-family: 'Consolas', 'Monaco', monospace;
  font-size: 12px;
  line-height: 1.6;
  max-height: 200px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
  
  .dark & {
    background-color: #262727;
    border-color: #363637;
  }
  
  &.error {
    background-color: #fef0f0;
    border-color: #fde2e2;
    color: #f56c6c;
    
    .dark & {
      background-color: #2b1d1d;
      border-color: #4d3535;
    }
  }
}
</style>
