<template>
  <div class="list-page-shell">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">Token 账单</h1>
        <p class="page-header__description">查看 AI 大模型的 Token 消耗记录与账单明细。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <!-- 搜索表单 -->
    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="用户ID">
        <el-input v-model="queryParams.userId" placeholder="请输入用户ID" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="模型名称">
        <el-input v-model="queryParams.model" placeholder="请输入模型名称" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="调用时间">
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
    </SearchForm>

    <!-- 表格 -->
    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="userId" label="用户ID" width="100" align="center" />
          <el-table-column prop="sessionId" label="会话ID" width="280" show-overflow-tooltip />
          <el-table-column prop="model" label="模型" width="150" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="primary">{{ row.model }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="inputTokens" label="输入Tokens" width="120" align="center" />
          <el-table-column prop="outputTokens" label="输出Tokens" width="120" align="center" />
          <el-table-column prop="totalTokens" label="总Tokens" width="120" align="center">
            <template #default="{ row }">
              <span style="font-weight: 500">{{ row.totalTokens }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="costCents" label="成本(分)" width="100" align="center" />
          <el-table-column prop="createTime" label="调用时间" width="170" align="center">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="table-shell__footer">
        <Pagination
          :total="total"
          :page="queryParams.current"
          :limit="queryParams.size"
          layout-mode="compact"
          :show-info="false"
          @pagination="handlePagination"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getAiUsagePage } from '@/api/ai'
import { formatDateTime } from '@/utils/format'
import Pagination from '@/components/Pagination/index.vue'
import SearchForm from '@/components/SearchForm/index.vue'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const dateRange = ref([])

const queryParams = reactive({
  current: 1,
  size: 10,
  userId: '',
  model: '',
  startDate: '',
  endDate: ''
})

async function fetchData() {
  loading.value = true
  try {
    const { data } = await getAiUsagePage(queryParams)
    tableData.value = data.records || []
    total.value = data.total || 0
  } catch (error) {
    ElMessage.error('获取Token账单失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.current = 1
  fetchData()
}

function handleReset() {
  dateRange.value = []
  queryParams.userId = ''
  queryParams.model = ''
  queryParams.startDate = ''
  queryParams.endDate = ''
  handleSearch()
}

function handleDateChange(val) {
  if (val && val.length === 2) {
    queryParams.startDate = val[0]
    queryParams.endDate = val[1]
  } else {
    queryParams.startDate = ''
    queryParams.endDate = ''
  }
}

function handlePagination({ page, limit }) {
  queryParams.current = page
  queryParams.size = limit
  fetchData()
}

onMounted(() => {
  fetchData()
})
</script>
