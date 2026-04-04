<template>
  <div class="list-page-shell user-page">
    <div class="page-header flex-shrink-0">
      <div class="page-header__content">
        <h1 class="page-header__title">用户管理</h1>
        <p class="page-header__description">管理系统用户账号，按角色与状态筛选，支持启用、禁用与信息维护。</p>
      </div>
      <div class="page-header__actions">
        <el-button :loading="loading" @click="fetchData">刷新数据</el-button>
      </div>
    </div>

    <SearchForm @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input v-model="queryParams.keyword" placeholder="用户名/手机号" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item label="角色">
        <DictSelect
          code="user_role"
          v-model="queryParams.role"
          placeholder="请选择"
          style="width: 120px"
        />
      </el-form-item>
      <el-form-item label="状态">
        <DictSelect
          code="user_status"
          v-model="queryParams.status"
          placeholder="请选择"
          style="width: 120px"
        />
      </el-form-item>
    </SearchForm>

    <div class="table-shell">
      <div class="table-shell__body">
        <el-table v-loading="loading" :data="tableData" border stripe style="width: 100%" height="100%">
          <el-table-column type="index" label="序号" width="60" align="center" :index="indexMethod" />
          <el-table-column label="用户信息" min-width="180">
            <template #default="{ row }">
              <div class="entity-title-row">
                <span>{{ row.nickname || row.username || '未设置昵称' }}</span>
                <el-tag size="small" :type="roleMap[row.role]?.type || 'info'">
                  {{ roleMap[row.role]?.text || '未知角色' }}
                </el-tag>
              </div>
              <div class="entity-subtext">@{{ row.username || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="mobile" label="手机号" width="130">
            <template #default="{ row }">
              {{ row.mobile || '-' }}
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="userStatusMap[row.status]?.type">
                {{ userStatusMap[row.status]?.text }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="lastLoginTime" label="最后登录" width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.lastLoginTime) }}
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="注册时间" width="170">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="handleDetail(row)">查看</el-button>
              <el-button
                link
                type="primary"
                @click="handleEdit(row)"
                :disabled="row.role === 1 && row.id !== userStore.userInfo.id"
              >
                编辑
              </el-button>

              <el-dropdown
                v-if="row.role !== 1"
                trigger="click"
                @command="(cmd) => handleCommand(cmd, row)"
              >
                <el-button link type="primary">
                  更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
                </el-button>

                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item
                      :command="row.status === 1 ? 'disable' : 'enable'"
                      :class="row.status === 1 ? 'warn-item' : 'success-item'"
                    >
                      {{ row.status === 1 ? '禁用账号' : '启用账号' }}
                    </el-dropdown-item>
                    <el-dropdown-item command="delete" class="danger-item">
                      删除
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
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
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown } from '@element-plus/icons-vue'
import { getUserPage, updateUserStatus, deleteUser } from '@/api/user'
import { formatDateTime, roleMap, userStatusMap } from '@/utils/format'
import { useUserStore } from '@/stores/user'
import SearchForm from '@/components/SearchForm/index.vue'
import Pagination from '@/components/Pagination/index.vue'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const queryParams = reactive({
  keyword: '',
  role: undefined,
  status: undefined,
  pageNo: 1,
  pageSize: 10
})

let reqId = 0

async function fetchData() {
  const id = ++reqId
  loading.value = true
  try {
    const res = await getUserPage(queryParams)
    if (id !== reqId) return

    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } catch (error) {
    if (id === reqId) {
      console.error('获取用户列表失败:', error)
    }
  } finally {
    if (id === reqId) loading.value = false
  }
}

function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

function handleReset() {
  queryParams.keyword = ''
  queryParams.role = undefined
  queryParams.status = undefined
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  fetchData()
}

function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

function indexMethod(index) {
  return (queryParams.pageNo - 1) * queryParams.pageSize + index + 1
}

function handleDetail(row) {
  router.push(`/user/detail/${row.id}`)
}

function handleEdit(row) {
  router.push({ path: `/user/detail/${row.id}`, query: { mode: 'edit' } })
}

function handleCommand(cmd, row) {
  if (cmd === 'disable' || cmd === 'enable') {
    handleToggleStatus(row)
  } else if (cmd === 'delete') {
    handleDelete(row)
  }
}

async function handleToggleStatus(row) {
  const newStatus = row.status === 1 ? 0 : 1
  const action = newStatus === 0 ? '禁用' : '启用'

  try {
    await ElMessageBox.confirm(
      `确定要${action}用户「${row.nickname || row.username}」吗？\n\n${action}后该用户将${newStatus === 0 ? '无法登录系统' : '恢复正常使用'}。`,
      `${action}确认`,
      {
        type: 'warning',
        confirmButtonText: `确认${action}`,
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }

  try {
    await updateUserStatus(row.id, newStatus)
    ElMessage.success(`${action}成功`)
    fetchData()
  } catch (error) {
    console.error('操作失败:', error)
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确定要删除用户「${row.nickname || row.username}」吗？\n\n此操作不可逆，请谨慎处理。`,
      '删除确认',
      {
        type: 'error',
        confirmButtonText: '确认删除',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }

  try {
    await deleteUser(row.id)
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

<style lang="scss" scoped>
.user-page {
  /* user-page specific styles */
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

:deep(.warn-item) {
  color: var(--el-color-warning);
}

:deep(.success-item) {
  color: var(--el-color-success);
}

:deep(.danger-item) {
  color: var(--el-color-danger);
}
</style>
