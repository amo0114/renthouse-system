<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="工单编号">
        <el-input v-model="queryParams.orderNo" placeholder="请输入工单编号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="报修类型">
        <DictSelect v-model="queryParams.type" code="repair_type" placeholder="请选择" clearable style="width: 120px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="待处理" :value="0" />
          <el-option label="处理中" :value="1" />
          <el-option label="已完成" :value="2" />
          <el-option label="已取消" :value="3" />
          <el-option label="已拒绝" :value="4" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="orderNo" label="工单编号" width="180" show-overflow-tooltip />
        
        <!-- 新增: 房源信息 -->
        <el-table-column label="房源信息" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <div v-if="row.houseName">
              <el-button link type="primary" @click="handleViewHouse(row.houseId)">
                {{ row.houseName }}
              </el-button>
              <span v-if="row.roomNum" class="text-gray">({{ row.roomNum }}室)</span>
            </div>
            <div v-else class="text-gray">-</div>
            <div v-if="row.houseAddress" class="text-small text-gray">{{ row.houseAddress }}</div>
          </template>
        </el-table-column>

        <el-table-column prop="title" label="报修标题" min-width="150" show-overflow-tooltip />
        
        <el-table-column prop="type" label="类型" width="100" align="center">
          <template #default="{ row }">
            {{ getRepairTypeText(row) }}
          </template>
        </el-table-column>

        <!-- 优化: 租客信息 -->
        <el-table-column label="租客信息" width="180">
          <template #default="{ row }">
            <div>{{ row.userName || row.userUsername || '-' }}</div>
            <div class="text-small text-gray">{{ row.contactPhone }}</div>
          </template>
        </el-table-column>

        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="repairStatusMap[row.status]?.type">
              {{ repairStatusMap[row.status]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="cost" label="维修费用" width="100" align="right">
          <template #default="{ row }">
            {{ row.cost ? `¥${row.cost}` : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="报修时间" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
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
    <el-dialog v-model="detailDialogVisible" title="报修详情" width="600px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="工单编号">{{ currentRepair.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="repairStatusMap[currentRepair.status]?.type">
            {{ repairStatusMap[currentRepair.status]?.text }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="房源">{{ currentRepair.houseName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="租客">{{ currentRepair.userName || '-' }} ({{ currentRepair.contactPhone }})</el-descriptions-item>
        <el-descriptions-item label="报修标题" :span="2">{{ currentRepair.title }}</el-descriptions-item>
        <el-descriptions-item label="报修类型">{{ getRepairTypeText(currentRepair) }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ currentRepair.contactPhone }}</el-descriptions-item>
        <el-descriptions-item label="方便时间" :span="2">{{ currentRepair.availableTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="问题描述" :span="2">{{ currentRepair.content || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理备注" :span="2" v-if="currentRepair.handleRemark">
          {{ currentRepair.handleRemark }}
        </el-descriptions-item>
        <el-descriptions-item label="维修费用" v-if="currentRepair.cost">
          ¥{{ currentRepair.cost }}
        </el-descriptions-item>
        <el-descriptions-item label="费用承担" v-if="currentRepair.costBearer">
          {{ costBearerMap[currentRepair.costBearer] }}
        </el-descriptions-item>
        <el-descriptions-item label="报修时间">{{ formatDateTime(currentRepair.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ formatDateTime(currentRepair.completeTime) }}</el-descriptions-item>
      </el-descriptions>
      
      <!-- 故障图片 -->
      <template v-if="currentRepair.images">
        <div class="section-title">故障图片</div>
        <div class="image-list">
          <el-image
            v-for="(img, index) in currentRepair.images.split(',')"
            :key="index"
            :src="img"
            :preview-src-list="currentRepair.images.split(',')"
            fit="cover"
            class="repair-image"
          />
        </div>
      </template>
      
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>

  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getRepairPage } from '@/api/repair'
import { formatDateTime, repairStatusMap } from '@/utils/format'
import { useDict } from '@/hooks/useDict'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const router = useRouter()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const { getLabel } = useDict(['repair_type'])

const queryParams = reactive({
  orderNo: '',
  type: undefined,
  status: undefined,
  pageNo: 1,
  pageSize: 10
})

// 费用承担映射
const costBearerMap = {
  1: '房东承担',
  2: '租客承担',
  3: '共同承担'
}

// 详情弹窗
const detailDialogVisible = ref(false)
const currentRepair = ref({})

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getRepairPage(queryParams)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取报修列表失败:', error)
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

function getRepairTypeText(row) {
  if (!row) return '-'
  if (row.typeName) return row.typeName
  return getLabel('repair_type', row.type) || '-'
}

// 查看详情
function handleViewDetail(row) {
  currentRepair.value = row
  detailDialogVisible.value = true
}

// 跳转到房源详情
function handleViewHouse(houseId) {
  if (houseId) {
    router.push({ name: 'HouseDetail', params: { id: houseId } })
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.section-title {
  font-size: 14px;
  font-weight: bold;
  margin: 20px 0 10px;
  padding-left: 10px;
  border-left: 3px solid #409eff;
}

.image-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  
  .repair-image {
    width: 100px;
    height: 100px;
    border-radius: 4px;
  }
}

.text-gray {
  color: #909399;
}

.text-small {
  font-size: 12px;
}
</style>
