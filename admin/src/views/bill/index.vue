<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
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

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="billNo" label="账单编号" width="180" />
        <el-table-column prop="billMonth" label="账单月份" width="100" align="center" />
        <el-table-column prop="billType" label="类型" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="billTypeMap[row.billType]?.type">
              {{ billTypeMap[row.billType]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="tenantName" label="租客" width="100">
          <template #default="{ row }">
            {{ row.tenantName || row.tenantUsername || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="应付金额" width="120" align="right">
          <template #default="{ row }">
            <span class="price-text">¥{{ row.totalAmount }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="paidAmount" label="已付金额" width="120" align="right">
          <template #default="{ row }">
            ¥{{ row.paidAmount || 0 }}
          </template>
        </el-table-column>
        <el-table-column prop="houseTitle" label="房源" width="160" show-overflow-tooltip />
        <el-table-column prop="dueDate" label="应付日期" width="120">
          <template #default="{ row }">
            {{ formatDate(row.dueDate) }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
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
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleViewDetail(row)">明细</el-button>
            <el-button 
              link 
              type="success" 
              v-if="row.status === 0 || row.status === 2"
              @click="handleConfirmPaid(row)"
            >
              核销
            </el-button>
            <el-button 
              link 
              type="danger" 
              v-if="row.status === 0"
              @click="handleVoid(row)"
            >
              作废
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

    <!-- 账单明细对话框 -->
    <el-dialog v-model="detailDialogVisible" title="账单明细" width="500px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="账单编号">{{ currentBill.billNo }}</el-descriptions-item>
        <el-descriptions-item label="账单月份">{{ currentBill.billMonth }}</el-descriptions-item>
        <el-descriptions-item label="租金">¥{{ currentBill.rentAmount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="水费">¥{{ currentBill.waterFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="电费">¥{{ currentBill.electricFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="燃气费">¥{{ currentBill.gasFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="物业费">¥{{ currentBill.propertyFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="其他费用">¥{{ currentBill.otherFee || 0 }}</el-descriptions-item>
        <el-descriptions-item label="其他说明" v-if="currentBill.otherRemark">
          {{ currentBill.otherRemark }}
        </el-descriptions-item>
        <el-descriptions-item label="应付总额">
          <span class="price-text">¥{{ currentBill.totalAmount }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="备注" v-if="currentBill.remark">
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
import { ref, reactive, onMounted } from 'vue'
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

// 账单类型映射，包含显示文本和标签类型
const billTypeMap = {
  1: { text: '月租', type: 'primary' },
  2: { text: '押金', type: 'warning' },
  3: { text: '水电费', type: 'info' },
  4: { text: '其他', type: '' }
}

const normalizeStatusCode = (status) => {
  if (typeof status === 'number') return status
  if (typeof status === 'string') {
    const entry = Object.entries(billStatusMap).find(([, v]) => v.text === status)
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

// 明细弹窗控制
const detailDialogVisible = ref(false)
const currentBill = ref({})

// 获取后台管理的账单列表数据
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

// 搜索操作
function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

// 重置搜索条件并重新加载
function handleReset() {
  queryParams.pageNo = 1
  fetchData()
}

// 分页变更处理
function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

// 打开侧边栏或弹窗查看账单明细
async function handleViewDetail(row) {
  try {
    const res = await getBillDetail(row.id)
    currentBill.value = res.data || row
  } catch (error) {
    currentBill.value = row
  }
  detailDialogVisible.value = true
}

// 管理员确认已支付（线下收款后的手动核销功能）
async function handleConfirmPaid(row) {
  await ElMessageBox.confirm('确认该账单已支付？', '核销确认', {
    type: 'warning'
  })
  
  try {
    await confirmBillPaid(row.id) // 调用确认接口
    ElMessage.success('核销成功')
    fetchData() // 刷新当前列表
  } catch (error) {
    console.error('核销失败:', error)
  }
}

// 作废账单操作
async function handleVoid(row) {
  await ElMessageBox.confirm('确定要作废该账单吗？此操作不可逆！', '警告', {
    type: 'warning'
  })
  
  try {
    await voidBill(row.id) // 调用作废接口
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
