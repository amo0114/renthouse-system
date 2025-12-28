<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="工单编号">
        <el-input v-model="queryParams.orderNo" placeholder="请输入工单编号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="报修类型">
        <el-select v-model="queryParams.type" placeholder="请选择" clearable style="width: 120px">
          <el-option label="水电问题" :value="1" />
          <el-option label="家电故障" :value="2" />
          <el-option label="家具损坏" :value="3" />
          <el-option label="门窗问题" :value="4" />
          <el-option label="其他问题" :value="5" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="待处理" :value="0" />
          <el-option label="处理中" :value="1" />
          <el-option label="已完成" :value="2" />
          <el-option label="已取消" :value="3" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="orderNo" label="工单编号" width="180" />
        <el-table-column prop="title" label="报修标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="type" label="类型" width="100" align="center">
          <template #default="{ row }">
            {{ repairTypeMap[row.type] }}
          </template>
        </el-table-column>
        <el-table-column prop="userName" label="报修人" width="100">
          <template #default="{ row }">
            {{ row.userName || row.userUsername || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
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
        <el-table-column label="操作" width="180" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleViewDetail(row)">详情</el-button>
            <el-button 
              link 
              type="warning" 
              v-if="row.status === 0"
              @click="handleProcess(row)"
            >
              处理
            </el-button>
            <el-button 
              link 
              type="success" 
              v-if="row.status === 1"
              @click="handleComplete(row)"
            >
              完成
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

    <!-- 详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="报修详情" width="600px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="工单编号">{{ currentRepair.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="repairStatusMap[currentRepair.status]?.type">
            {{ repairStatusMap[currentRepair.status]?.text }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="报修标题" :span="2">{{ currentRepair.title }}</el-descriptions-item>
        <el-descriptions-item label="报修类型">{{ repairTypeMap[currentRepair.type] }}</el-descriptions-item>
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

    <!-- 处理对话框 -->
    <el-dialog v-model="processDialogVisible" title="处理报修" width="450px">
      <el-form :model="processForm" label-width="80px">
        <el-form-item label="处理备注">
          <el-input
            v-model="processForm.handleRemark"
            type="textarea"
            :rows="3"
            placeholder="请输入处理备注"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="processDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="confirmProcess">
          确认处理
        </el-button>
      </template>
    </el-dialog>

    <!-- 完成对话框 -->
    <el-dialog v-model="completeDialogVisible" title="完成报修" width="450px">
      <el-form :model="completeForm" label-width="80px">
        <el-form-item label="维修费用">
          <el-input-number 
            v-model="completeForm.cost" 
            :min="0" 
            :precision="2"
            placeholder="请输入费用"
          />
        </el-form-item>
        <el-form-item label="费用承担">
          <el-select v-model="completeForm.costBearer" placeholder="请选择" style="width: 100%">
            <el-option label="房东承担" :value="1" />
            <el-option label="租客承担" :value="2" />
            <el-option label="共同承担" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理备注">
          <el-input
            v-model="completeForm.handleRemark"
            type="textarea"
            :rows="3"
            placeholder="请输入完成备注"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="completeDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="confirmComplete">
          确认完成
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getRepairPage, handleRepair, completeRepair } from '@/api/repair'
import { formatDateTime, repairStatusMap, repairTypeMap } from '@/utils/format'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  orderNo: '',
  type: undefined,
  status: undefined,
  page: 1,
  size: 10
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

// 处理弹窗
const processDialogVisible = ref(false)
const processForm = reactive({
  handleRemark: ''
})

// 完成弹窗
const completeDialogVisible = ref(false)
const completeForm = reactive({
  cost: 0,
  costBearer: 1,
  handleRemark: ''
})

const submitLoading = ref(false)

// 获取列表
async function fetchData() {
  loading.value = true
  try {
    const res = await getRepairPage(queryParams)
    tableData.value = res.data?.list || []
    total.value = res.data?.total || 0
  } catch (error) {
    console.error('获取报修列表失败:', error)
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
function handleViewDetail(row) {
  currentRepair.value = row
  detailDialogVisible.value = true
}

// 开始处理
function handleProcess(row) {
  currentRepair.value = row
  processForm.handleRemark = ''
  processDialogVisible.value = true
}

// 确认处理
async function confirmProcess() {
  submitLoading.value = true
  try {
    await handleRepair(currentRepair.value.id, {
      handleRemark: processForm.handleRemark
    })
    ElMessage.success('已开始处理')
    processDialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error('处理失败:', error)
  } finally {
    submitLoading.value = false
  }
}

// 完成报修
function handleComplete(row) {
  currentRepair.value = row
  completeForm.cost = 0
  completeForm.costBearer = 1
  completeForm.handleRemark = ''
  completeDialogVisible.value = true
}

// 确认完成
async function confirmComplete() {
  submitLoading.value = true
  try {
    await completeRepair(currentRepair.value.id, completeForm)
    ElMessage.success('报修已完成')
    completeDialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error('完成失败:', error)
  } finally {
    submitLoading.value = false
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
</style>
