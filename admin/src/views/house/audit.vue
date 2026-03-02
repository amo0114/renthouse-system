<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input v-model="queryParams.keyword" placeholder="房源标题/地址" clearable style="width: 200px" />
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="title" label="房源标题" min-width="200" show-overflow-tooltip />
        <el-table-column label="地址" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.city }}{{ row.district }} {{ row.address }}
          </template>
        </el-table-column>
        <el-table-column prop="area" label="面积" width="100" align="center">
          <template #default="{ row }">
            {{ row.area }}㎡
          </template>
        </el-table-column>
        <el-table-column prop="rent" label="月租金" width="120" align="right">
          <template #default="{ row }">
            <span class="price-text">¥{{ row.rent }}</span>
          </template>
        </el-table-column>
        <el-table-column label="户型" width="100" align="center">
          <template #default="{ row }">
            {{ row.roomNum }}室{{ row.hallNum }}厅
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDetail(row)">查看</el-button>
            <el-button link type="success" @click="handleAudit(row, 1)">通过</el-button>
            <el-button link type="danger" @click="handleAudit(row, 3)">拒绝</el-button>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        :total="total"
        :page="queryParams.page"
        :limit="queryParams.size"
        @pagination="handlePagination"
      />
    </div>

    <!-- 拒绝原因对话框 -->
    <el-dialog v-model="rejectDialogVisible" title="拒绝原因" width="400px">
      <el-input
        v-model="rejectRemark"
        type="textarea"
        :rows="4"
        placeholder="请输入拒绝原因"
      />
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="confirmReject">
          确认拒绝
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPendingHouseList, auditHouse } from '@/api/house'
import { formatDateTime } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const router = useRouter()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  keyword: '',
  page: 1,
  size: 10
})

// 拒绝相关
const rejectDialogVisible = ref(false)
const rejectRemark = ref('')
const submitLoading = ref(false)
const currentRow = ref(null)

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getPendingHouseList(queryParams)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取待审核房源失败:', error)
  } finally {
    loading.value = false
  }
}

// 搜索
function handleSearch() {
  queryParams.page = 1
  fetchData()
}

// 重置
function handleReset() {
  queryParams.page = 1
  fetchData()
}

// 分页
function handlePagination({ page, limit }) {
  queryParams.page = page
  queryParams.size = limit
  fetchData()
}

// 查看详情
function handleDetail(row) {
  router.push(`/house/detail/${row.id}`)
}

// 审核
async function handleAudit(row, status) {
  if (status === 3) {
    currentRow.value = row
    rejectRemark.value = ''
    rejectDialogVisible.value = true
  } else {
    await ElMessageBox.confirm('确定要通过该房源吗？', '提示', { type: 'warning' })
    
    try {
      await auditHouse(row.id, { status: 1 })
      ElMessage.success('审核通过')
      fetchData()
    } catch (error) {
      console.error('审核失败:', error)
    }
  }
}

// 确认拒绝
async function confirmReject() {
  if (!rejectRemark.value.trim()) {
    ElMessage.warning('请输入拒绝原因')
    return
  }
  
  submitLoading.value = true
  try {
    await auditHouse(currentRow.value.id, {
      status: 3,
      auditRemark: rejectRemark.value
    })
    ElMessage.success('已拒绝')
    rejectDialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error('拒绝失败:', error)
  } finally {
    submitLoading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>
