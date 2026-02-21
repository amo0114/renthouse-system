<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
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
      <el-form-item label="房源ID">
        <el-input v-model="queryParams.houseId" placeholder="请输入房源ID" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="房东ID">
        <el-input v-model="queryParams.landlordId" placeholder="请输入房东ID" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="手机号">
        <el-input v-model="queryParams.contactPhone" placeholder="请输入预约人手机号" clearable style="width: 160px" />
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="appointNo" label="预约编号" width="200" />
        <el-table-column prop="houseTitle" label="房源" min-width="180"  show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.houseTitle || row.houseAddress || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="contactName" label="预约人" width="100" />
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
        <el-table-column prop="appointDate" label="预约日期" width="120">
          <template #default="{ row }">
            {{ formatDate(row.appointDate) }}
          </template>
        </el-table-column>
        <el-table-column prop="appointTime" label="预约时段" width="120" align="center" />
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="appointmentStatusMap[row.status]?.type">
              {{ appointmentStatusMap[row.status]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="预约时间" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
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
    <el-dialog v-model="detailDialogVisible" title="预约详情" width="500px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="预约编号">{{ currentAppointment.appointNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="appointmentStatusMap[currentAppointment.status]?.type">
            {{ appointmentStatusMap[currentAppointment.status]?.text }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="房源" :span="2">
          {{ currentAppointment.houseTitle || currentAppointment.houseAddress || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="预约人">{{ currentAppointment.contactName }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ currentAppointment.contactPhone }}</el-descriptions-item>
        <el-descriptions-item label="预约日期">{{ formatDate(currentAppointment.appointDate) }}</el-descriptions-item>
        <el-descriptions-item label="预约时段">{{ currentAppointment.appointTime }}</el-descriptions-item>
        <el-descriptions-item label="留言" :span="2">{{ currentAppointment.message || '-' }}</el-descriptions-item>
        <el-descriptions-item label="取消原因" :span="2" v-if="currentAppointment.cancelReason">
          {{ currentAppointment.cancelReason }}
        </el-descriptions-item>
        <el-descriptions-item label="取消方" v-if="currentAppointment.cancelBy">
          {{ currentAppointment.cancelBy === 1 ? '租客' : '房东' }}
        </el-descriptions-item>
        <el-descriptions-item label="预约时间">{{ formatDateTime(currentAppointment.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间" v-if="currentAppointment.completeTime">
          {{ formatDateTime(currentAppointment.completeTime) }}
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

// 详情弹窗
const detailDialogVisible = ref(false)
const currentAppointment = ref({})

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getAppointmentPage(queryParams)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取预约列表失败:', error)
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
function handleViewDetail(row) {
  currentAppointment.value = row
  detailDialogVisible.value = true
}

onMounted(() => {
  fetchData()
})
</script>
