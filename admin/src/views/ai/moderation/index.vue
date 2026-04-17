<template>
  <div class="list-page-shell">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">内容审核日志</h1>
        <p class="page-header__description">查看 AI 内容安全审核拦截记录，追踪违规内容及异常请求。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <!-- 搜索表单 -->
    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="用户ID">
        <el-input v-model="queryParams.userId" placeholder="请输入用户ID" clearable style="width: 120px" />
      </el-form-item>
      <el-form-item label="审核场景">
        <el-select v-model="queryParams.scene" placeholder="请选择" clearable style="width: 120px">
          <el-option label="输入(INPUT)" value="INPUT" />
          <el-option label="输出(OUTPUT)" value="OUTPUT" />
        </el-select>
      </el-form-item>
      <el-form-item label="规则类型">
        <el-select v-model="queryParams.ruleType" placeholder="请选择" clearable style="width: 160px">
          <el-option label="敏感词(SENSITIVE_WORD)" value="SENSITIVE_WORD" />
          <el-option label="注入(PROMPT_INJECTION)" value="PROMPT_INJECTION" />
          <el-option label="云审核(CLOUD_MODERATION)" value="CLOUD_MODERATION" />
        </el-select>
      </el-form-item>
      <el-form-item label="执行动作">
        <el-select v-model="queryParams.action" placeholder="请选择" clearable style="width: 120px">
          <el-option label="拦截(BLOCK)" value="BLOCK" />
          <el-option label="打码(MASK)" value="MASK" />
          <el-option label="警告通过(PASS_WITH_WARN)" value="PASS_WITH_WARN" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="userId" label="用户ID" width="100" align="center" />
          <el-table-column prop="sessionId" label="会话ID" width="220" show-overflow-tooltip />
          <el-table-column prop="scene" label="场景" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.scene === 'INPUT' ? 'info' : 'warning'">
                {{ row.scene }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="ruleType" label="规则类型" width="160" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="danger" v-if="row.ruleType === 'SENSITIVE_WORD'">敏感词</el-tag>
              <el-tag size="small" type="danger" effect="dark" v-else-if="row.ruleType === 'PROMPT_INJECTION'">Prompt注入</el-tag>
              <el-tag size="small" type="warning" v-else>{{ row.ruleType }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="hitWords" label="命中词/规则" width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span style="color: var(--el-color-danger)">{{ row.hitWords || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="action" label="动作" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.action === 'BLOCK' ? 'danger' : 'warning'">
                {{ row.action }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="contentSample" label="内容样本(前256字)" min-width="250" show-overflow-tooltip />
          <el-table-column prop="createTime" label="时间" width="170" align="center">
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
import { getAiModerationPage } from '@/api/ai'
import { formatDateTime } from '@/utils/format'
import Pagination from '@/components/Pagination/index.vue'
import SearchForm from '@/components/SearchForm/index.vue'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  current: 1,
  size: 10,
  userId: '',
  scene: '',
  ruleType: '',
  action: ''
})

async function fetchData() {
  loading.value = true
  try {
    const { data } = await getAiModerationPage(queryParams)
    tableData.value = data.records || []
    total.value = data.total || 0
  } catch (error) {
    ElMessage.error('获取审核日志失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  queryParams.current = 1
  fetchData()
}

function handleReset() {
  queryParams.userId = ''
  queryParams.scene = ''
  queryParams.ruleType = ''
  queryParams.action = ''
  handleSearch()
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
