<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="合同编号">
        <el-input v-model="queryParams.contractNo" placeholder="请输入合同编号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 140px">
          <el-option label="待签署" :value="0" />
          <el-option label="待房东签" :value="1" />
          <el-option label="待租客签" :value="2" />
          <el-option label="已生效" :value="3" />
          <el-option label="已到期" :value="4" />
          <el-option label="已解约" :value="5" />
          <el-option label="已作废" :value="6" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="contractNo" label="合同编号" width="180" />
        <el-table-column prop="houseTitle" label="房源" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.houseTitle || row.houseAddress || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="tenantName" label="租客" width="100">
          <template #default="{ row }">
            {{ row.tenantName || row.tenantUsername || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="landlordName" label="房东" width="100">
          <template #default="{ row }">
            {{ row.landlordName || row.landlordUsername || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="rentMoney" label="月租金" width="120" align="right">
          <template #default="{ row }">
            <span class="price-text">¥{{ row.rentMoney }}</span>
          </template>
        </el-table-column>
        <el-table-column label="租期" width="200">
          <template #default="{ row }">
            {{ formatDate(row.startDate) }} 至 {{ formatDate(row.endDate) }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="agreementStatusMap[row.status]?.type">
              {{ agreementStatusMap[row.status]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDetail(row)">查看</el-button>
            <el-button link type="success" @click="handleExport(row)">导出</el-button>
            <el-button
              link
              type="danger"
              v-if="row.status === 3"
              @click="handleTerminate(row)"
            >
              终止
            </el-button>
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

    <!-- 终止合同对话框 -->
    <el-dialog v-model="terminateDialogVisible" title="终止合同" width="450px">
      <el-form :model="terminateForm" label-width="80px">
        <el-form-item label="终止原因" required>
          <el-input
            v-model="terminateForm.terminateReason"
            type="textarea"
            :rows="4"
            placeholder="请输入终止原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="terminateDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="confirmTerminate">
          确认终止
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAgreementPage, terminateAgreement, exportAgreement } from '@/api/agreement'
import { formatDate, formatDateTime, agreementStatusMap } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const router = useRouter()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  contractNo: '',
  status: undefined,
  pageNo: 1,
  pageSize: 10
})

// 终止相关
const terminateDialogVisible = ref(false)
const terminateForm = reactive({
  terminateReason: ''
})
const submitLoading = ref(false)
const currentRow = ref(null)
const exportLoading = ref(false)

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getAgreementPage({
        pageNo: queryParams.pageNo,
        pageSize: queryParams.pageSize,
        contractNo: queryParams.contractNo,
        status: queryParams.status
    })
    // 兼容处理：MyBatisPlus Page对象通常在 data.records
    // 如果 request.js 已经解包了 Result.data，则直接取 records
    // 这里假设 request.js 返回的是 Result.data (即 Page 对象)
    const pageData = res.data || res
    tableData.value = pageData.records || []
    total.value = Number(pageData.total) || 0
  } catch (error) {
    // Error already handled by request.js interceptor
  } finally {
    loading.value = false
  }
}

// 搜索
function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

// 重置
function handleReset() {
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
function handleDetail(row) {
  router.push(`/agreement/detail/${row.id}`)
}

// 终止合同
function handleTerminate(row) {
  currentRow.value = row
  terminateForm.terminateReason = ''
  terminateDialogVisible.value = true
}

// 确认终止
async function confirmTerminate() {
  if (!terminateForm.terminateReason.trim()) {
    ElMessage.warning('请输入终止原因')
    return
  }
  
  submitLoading.value = true
  try {
    await terminateAgreement(currentRow.value.id, {
      terminateReason: terminateForm.terminateReason
    })
    ElMessage.success('合同已终止')
    terminateDialogVisible.value = false
    fetchData()
  } catch (error) {
    // Error already handled by request.js interceptor
  } finally {
    submitLoading.value = false
  }
}

// 导出单条合同
async function handleExport(row) {
  try {
    await ElMessageBox.confirm(
      `确定要导出合同 ${row.contractNo} 吗？`,
      '导出确认',
      {
        confirmButtonText: '确定导出',
        cancelButtonText: '取消',
        type: 'info'
      }
    )
  } catch {
    return
  }

  exportLoading.value = true
  try {
    const res = await exportAgreement(row.id)
    // 创建下载链接
    const blob = new Blob([res], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
    })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `合同_${row.contractNo}.xlsx`
    link.click()
    window.URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (error) {
    // Error already handled by request.js interceptor
  } finally {
    exportLoading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>
