<template>
  <div class="list-page-shell bill-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">账单管理</h1>
        <p class="page-header__description">聚焦逾期、待支付与作废账单，降低账务确认和异常处理的操作成本。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="账单编号">
        <el-input v-model="queryParams.billNo" placeholder="请输入账单编号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="账单月份">
        <el-date-picker
          v-model="queryParams.billMonth"
          type="month"
          placeholder="选择月份"
          format="YYYY-MM"
          value-format="YYYY-MM"
          style="width: 150px"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="待支付" :value="0" />
          <el-option label="已支付" :value="1" />
          <el-option label="已逾期" :value="2" />
          <el-option label="已作废" :value="3" />
        </el-select>
      </el-form-item>
      <el-form-item label="账单类型">
        <el-select v-model="queryParams.billType" placeholder="请选择" clearable style="width: 120px">
          <el-option label="月租" :value="1" />
          <el-option label="押金" :value="2" />
          <el-option label="水电费" :value="3" />
          <el-option label="其他" :value="4" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="billNo" label="账单编号" width="180" />
          <el-table-column prop="billMonth" label="账单月份" width="110" align="center" />
          <el-table-column prop="billType" label="类型" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="billTypeMap[row.billType]?.type">
                {{ billTypeMap[row.billType]?.text }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="tenantName" label="租客" width="120">
            <template #default="{ row }">
              {{ row.tenantName || row.tenantUsername || '-' }}
            </template>
          </el-table-column>
          <el-table-column prop="houseTitle" label="房源" min-width="180" show-overflow-tooltip />
          <el-table-column prop="totalAmount" label="应付金额" width="120" align="right">
            <template #default="{ row }">
              <span class="price-text">¥{{ row.totalAmount || 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="paidAmount" label="已付金额" width="120" align="right">
            <template #default="{ row }">
              ¥{{ row.paidAmount || 0 }}
            </template>
          </el-table-column>
          <el-table-column prop="dueDate" label="应付日期" width="120">
            <template #default="{ row }">
              {{ formatDate(row.dueDate) }}
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="getStatusType(row.status)">
                {{ getStatusText(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="payTime" label="支付时间" width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.payTime) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="handleViewDetail(row)">明细</el-button>
              <el-button
                v-if="row.status === 0 || row.status === 2"
                link
                type="success"
                @click="handleConfirmPaid(row)"
              >
                核销
              </el-button>
              <el-button
                v-if="row.status === 0"
                link
                type="danger"
                @click="handleVoid(row)"
              >
                作废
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

    <el-dialog v-model="detailDialogVisible" title="账单明细" width="560px">
      <div class="bill-detail-summary">
        <div>
          <div class="bill-detail-summary__label">账单编号</div>
          <div class="bill-detail-summary__value">{{ currentBill.billNo || '-' }}</div>
        </div>
        <div>
          <div class="bill-detail-summary__label">账单月份</div>
          <div class="bill-detail-summary__value">{{ currentBill.billMonth || '-' }}</div>
        </div>
        <div>
          <div class="bill-detail-summary__label">应付总额</div>
          <div class="bill-detail-summary__value price-text">¥{{ currentBill.totalAmount || 0 }}</div>
        </div>
      </div>

      <el-descriptions :column="1" border>
        <el-descriptions-item label="租金">¥{{ currentBill.rentAmount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="水费">¥{{ currentBill.waterFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="电费">¥{{ currentBill.electricFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="燃气费">¥{{ currentBill.gasFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="物业费">¥{{ currentBill.propertyFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="其他费用">¥{{ currentBill.otherFee || 0 }}</el-descriptions-item>
        <el-descriptions-item v-if="currentBill.otherRemark" label="其他说明">
          {{ currentBill.otherRemark }}
        </el-descriptions-item>
        <el-descriptions-item v-if="currentBill.remark" label="备注">
          {{ currentBill.remark }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getBillPage, getBillDetail, confirmBillPaid, voidBill } from '@/api/bill'
import { formatDate, formatDateTime, billStatusMap } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  billNo: '',
  billMonth: '',
  status: undefined,
  billType: undefined,
  pageNo: 1,
  pageSize: 10
})

const billTypeMap = {
  1: { text: '月租', type: 'primary' },
  2: { text: '押金', type: 'warning' },
  3: { text: '水电费', type: 'info' },
  4: { text: '其他', type: '' }
}

const detailDialogVisible = ref(false)
const currentBill = ref({})

const normalizeStatusCode = (status) => {
  if (typeof status === 'number') return status
  if (typeof status === 'string') {
    const entry = Object.entries(billStatusMap).find(([, value]) => value.text === status)
    if (entry) return Number(entry[0])
  }
  return null
}

const getStatusText = (status) => {
  const code = normalizeStatusCode(status)
  return billStatusMap[code]?.text || (typeof status === 'string' ? status : '未知')
}

const getStatusType = (status) => {
  const code = normalizeStatusCode(status)
  return billStatusMap[code]?.type || ''
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getBillPage(queryParams)
    const pageData = res.data || {}
    tableData.value = pageData.records || []
    total.value = Number(pageData.total) || 0
  } catch (error) {
    console.error('获取账单列表失败:', error)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

function handleReset() {
  queryParams.billNo = ''
  queryParams.billMonth = ''
  queryParams.status = undefined
  queryParams.billType = undefined
  queryParams.pageNo = 1
  fetchData()
}

function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

async function handleViewDetail(row) {
  try {
    const res = await getBillDetail(row.id)
    currentBill.value = res.data || row
  } catch (error) {
    currentBill.value = row
  }
  detailDialogVisible.value = true
}

async function handleConfirmPaid(row) {
  try {
    await ElMessageBox.confirm(
      `确认将账单 ${row.billNo} 标记为已支付吗？\n\n应付金额：¥${row.totalAmount || 0}`,
      '核销确认',
      {
        type: 'warning',
        confirmButtonText: '确认核销',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }

  try {
    await confirmBillPaid(row.id)
    ElMessage.success('核销成功')
    fetchData()
  } catch (error) {
    console.error('核销失败:', error)
  }
}

async function handleVoid(row) {
  try {
    await ElMessageBox.confirm(
      `确定作废账单 ${row.billNo} 吗？\n\n作废后将无法恢复，请谨慎操作。`,
      '作废确认',
      {
        type: 'warning',
        confirmButtonText: '确认作废',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }

  try {
    await voidBill(row.id)
    ElMessage.success('账单已作废')
    fetchData()
  } catch (error) {
    console.error('作废失败:', error)
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.bill-page {
  /* bill-page specific styles */
}

.bill-detail-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.bill-detail-summary__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}

.bill-detail-summary__value {
  font-size: 18px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}
</style>
