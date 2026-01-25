<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input v-model="queryParams.keyword" placeholder="房源标题/地址" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item label="状态">
        <DictSelect 
          code="house_status" 
          v-model="queryParams.status" 
          placeholder="请选择" 
          style="width: 120px" 
        />
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column label="封面图" width="120" align="center">
          <template #default="{ row }">
            <el-image 
              v-if="row.coverUrl" 
              :src="row.coverUrl" 
              :preview-src-list="[row.coverUrl]"
              :preview-teleported="true"
              fit="cover"
              style="width: 80px; height: 60px; border-radius: 4px;"
              :preview-disabled="!row.coverUrl"
            />
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="房源标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.city }}{{ row.district }} {{ row.address }}
          </template>
        </el-table-column>
        <el-table-column prop="roomType" label="房型" width="120" align="center">
          <template #default="{ row }">
            {{ row.roomNum }}室{{ row.hallNum }}厅{{ row.toiletNum }}卫
          </template>
        </el-table-column>
        <el-table-column prop="area" label="面积" width="100" align="center">
          <template #default="{ row }">
            {{ row.area }}㎡
          </template>
        </el-table-column>
        <el-table-column prop="rent" label="月租金" width="120" align="center">
          <template #default="{ row }">
            <span class="price-text">¥{{ row.rent?.toLocaleString() || '0' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tooltip
              v-if="row.status === 3 && (row.offlineReason || row.auditRemark)"
              :content="(row.offlineReason ? '下架原因: ' + row.offlineReason : '拒绝原因: ' + row.auditRemark)"
              placement="top"
            >
              <el-tag :type="dictMap['house_status']?.find(item => item.value == row.status)?.style">
                {{ getLabel('house_status', row.status) }}
                <el-icon class="el-icon--right"><InfoFilled /></el-icon>
              </el-tag>
            </el-tooltip>
            <el-tag v-else :type="dictMap['house_status']?.find(item => item.value == row.status)?.style">
              {{ getLabel('house_status', row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="landlordName" label="房东" width="100" align="center">
          <template #default="{ row }">
            {{ row.landlordName || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="viewCount" label="浏览量" width="80" align="center" />
        <el-table-column prop="createTime" label="发布时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDetail(row)">查看</el-button>
            <el-button link type="success" v-if="row.status === 0" @click="handleAudit(row, 1)">
              通过
            </el-button>
            <el-button link type="danger" v-if="row.status === 0" @click="handleAudit(row, 3)">
              拒绝
            </el-button>
            <el-button link type="warning" v-if="row.status === 1" @click="handleOffline(row)">
              下架
            </el-button>
            <el-button link type="danger" @click="handleDelete(row)">
              删除
            </el-button>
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

    <!-- 下架原因对话框 -->
    <el-dialog v-model="offlineDialogVisible" title="下架原因" width="400px">
      <el-input
        v-model="offlineReason"
        type="textarea"
        :rows="4"
        placeholder="请输入下架原因"
      />
      <template #footer>
        <el-button @click="offlineDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="offlineSubmitLoading" @click="confirmOffline">
          确认下架
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { InfoFilled } from '@element-plus/icons-vue'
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

const queryParams = reactive({
  keyword: '',
  status: undefined,
  page: 1,
  size: 10
})

// 拒绝相关
const rejectDialogVisible = ref(false)
const rejectRemark = ref('')
const submitLoading = ref(false)
const currentRow = ref(null)
const offlineDialogVisible = ref(false)
const offlineReason = ref('')
const offlineSubmitLoading = ref(false)
const offlineRow = ref(null)

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getHousePage(queryParams)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取房源列表失败:', error)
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
    // 拒绝需要填写原因
    currentRow.value = row
    rejectRemark.value = ''
    rejectDialogVisible.value = true
  } else {
    // 通过
    await ElMessageBox.confirm('确定要通过该房源吗？', '提示', {
      type: 'warning'
    })
    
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

// 下架
async function handleOffline(row) {
  offlineRow.value = row
  offlineReason.value = ''
  offlineDialogVisible.value = true
}

async function confirmOffline() {
  if (!offlineReason.value.trim()) {
    ElMessage.warning('请输入下架原因')
    return
  }

  offlineSubmitLoading.value = true
  try {
    await offlineHouse(offlineRow.value.id, { offlineReason: offlineReason.value })
    ElMessage.success('下架成功')
    offlineDialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error('下架失败:', error)
  } finally {
    offlineSubmitLoading.value = false
  }
}

// 删除
async function handleDelete(row) {
  await ElMessageBox.confirm('确定要删除该房源吗？此操作不可恢复！', '警告', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  
  try {
    await deleteHouse(row.id)
    ElMessage.success('删除成功')
    fetchData()
  } catch (error) {
    console.error('删除失败:', error)
  }
}

onMounted(() => {
  fetchData()
})
</script>

