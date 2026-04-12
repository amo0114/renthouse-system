<template>
  <div class="list-page-shell agreement-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">合同管理</h1>
        <p class="page-header__description">集中管理租赁合同，关注签署进度、到期提醒与解约记录，降低合同履约风险。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <SearchForm @search="handleSearch" @reset="handleReset">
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

    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="contractNo" label="合同编号" width="180" />
          <el-table-column label="房源信息" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="entity-title-row">
                <span>{{ row.houseTitle || row.houseAddress || '未关联房源' }}</span>
              </div>
              <div v-if="row.houseAddress && row.houseTitle" class="entity-subtext">{{ row.houseAddress }}</div>
            </template>
          </el-table-column>
          <el-table-column label="签约方" min-width="160">
            <template #default="{ row }">
              <div class="party-row">
                <span class="party-label">房东：</span>
                <span>{{ row.landlordName || row.landlordUsername || '-' }}</span>
              </div>
              <div class="party-row">
                <span class="party-label">租客：</span>
                <span>{{ row.tenantName || row.tenantUsername || '-' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="rentMoney" label="月租金" width="120" align="right">
            <template #default="{ row }">
              <span class="price-text">¥{{ row.rentMoney || 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="租期" width="200">
            <template #default="{ row }">
              <div class="date-range">
                <span>{{ formatDate(row.startDate) }}</span>
                <span class="date-separator">至</span>
                <span>{{ formatDate(row.endDate) }}</span>
              </div>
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

    <el-dialog v-model="terminateDialogVisible" title="终止合同" width="480px">
      <div class="terminate-warning">
        <el-icon class="warning-icon"><WarningFilled /></el-icon>
        <div class="warning-content">
          <div class="warning-title">终止合同后将无法恢复</div>
          <div class="warning-desc">请确认已与签约方沟通一致，并填写终止原因备案。</div>
        </div>
      </div>

      <el-form :model="terminateForm" label-width="80px" style="margin-top: 20px;">
        <el-form-item label="终止原因" required>
          <el-input
            v-model="terminateForm.terminateReason"
            type="textarea"
            :rows="4"
            placeholder="请输入终止原因，将作为合同存档依据"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="terminateDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitLoading" @click="confirmTerminate">
          确认终止
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { WarningFilled } from '@element-plus/icons-vue'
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

const terminateDialogVisible = ref(false)
const terminateForm = reactive({
  terminateReason: ''
})
const submitLoading = ref(false)
const currentRow = ref(null)
const exportLoading = ref(false)

async function fetchData() {
  loading.value = true
  try {
    const res = await getAgreementPage({
      pageNo: queryParams.pageNo,
      pageSize: queryParams.pageSize,
      contractNo: queryParams.contractNo,
      status: queryParams.status
    })
    const pageData = res.data || res
    tableData.value = pageData.records || []
    total.value = Number(pageData.total) || 0
  } catch (error) {
    console.error('获取合同列表失败:', error)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

function handleReset() {
  queryParams.contractNo = ''
  queryParams.status = undefined
  queryParams.pageNo = 1
  fetchData()
}

function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

function handleDetail(row) {
  router.push(`/agreement/detail/${row.id}`)
}

function handleTerminate(row) {
  currentRow.value = row
  terminateForm.terminateReason = ''
  terminateDialogVisible.value = true
}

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
    console.error('终止失败:', error)
  } finally {
    submitLoading.value = false
  }
}

async function handleExport(row) {
  try {
    await ElMessageBox.confirm(
      `确定要导出合同「${row.contractNo}」吗？\n\n将生成 Excel 文件下载到本地。`,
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
    console.error('导出失败:', error)
  } finally {
    exportLoading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.agreement-page {
  /* agreement-page specific styles */
}

.entity-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.entity-subtext {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.party-row {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;

  .party-label {
    color: var(--el-text-color-secondary);
  }
}

.date-range {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;

  .date-separator {
    color: var(--el-text-color-secondary);
  }
}

.terminate-warning {
  display: flex;
  gap: 12px;
  padding: 16px;
  background: rgba(245, 108, 108, 0.08);
  border-radius: 8px;
  border: 1px solid rgba(245, 108, 108, 0.2);

  .warning-icon {
    font-size: 24px;
    color: var(--el-color-danger);
    flex-shrink: 0;
  }

  .warning-content {
    .warning-title {
      font-weight: 600;
      color: var(--el-text-color-primary);
      margin-bottom: 4px;
    }

    .warning-desc {
      font-size: 13px;
      color: var(--el-text-color-secondary);
    }
  }
}
</style>
