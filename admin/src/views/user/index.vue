<template>
  <div class="app-container">
    <!-- 搜索表单 -->
    <SearchForm v-model="queryParams" @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input v-model="queryParams.keyword" placeholder="用户名/手机号" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item label="角色">
        <el-select v-model="queryParams.role" placeholder="请选择" clearable style="width: 120px">
          <el-option label="管理员" :value="1" />
          <el-option label="房东" :value="2" />
          <el-option label="租客" :value="3" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option label="正常" :value="1" />
          <el-option label="禁用" :value="0" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <!-- 表格 -->
    <div class="table-container">
      <el-table v-loading="loading" :data="tableData" border stripe style="width: 100%">
        <el-table-column type="index" label="序号" width="60" align="center" :index="indexMethod" />
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column prop="nickname" label="昵称" min-width="120" />
        <el-table-column prop="mobile" label="手机号" width="130">
          <template #default="{ row }">
            {{ row.mobile || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="role" label="角色" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="roleMap[row.role]?.type">
              {{ roleMap[row.role]?.text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80" align="center">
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
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleDetail(row)">查看</el-button>
            <el-button 
              link 
              :type="row.status === 1 ? 'danger' : 'success'" 
              @click="handleToggleStatus(row)"
              v-if="row.role !== 1"
            >
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
            <el-button 
              link 
              type="success" 
              @click="handleEdit(row)"
              :disabled="row.role === 1 && row.id !== userStore.userInfo.id"
            >
              编辑
            </el-button>
            <el-button 
              link 
              type="danger" 
              @click="handleDelete(row)"
              v-if="row.role !== 1"
            >
              删除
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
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

// 获取列表
async function fetchData() {
  const id = ++reqId
  loading.value = true
  try {
    const res = await getUserPage(queryParams)
    if (id !== reqId) return

    // 后端返回的数据结构：{ records: [], total: 6, current: 1, size: 10, pages: 1 }
    // 直接使用后端数据，不做前端排序
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (error) {
    if (id === reqId) {
      console.error('获取用户列表失败:', error)
    }
  } finally {
    if (id === reqId) loading.value = false
  }
}

// 搜索
function handleSearch() {
  queryParams.pageNo = 1
  fetchData()
}

// 重置
function handleReset() {
  queryParams.keyword = ''
  queryParams.role = undefined
  queryParams.status = undefined
  queryParams.pageNo = 1
  queryParams.pageSize = 10
  fetchData()
}

// 分页
function handlePagination({ page, limit }) {
  queryParams.pageNo = page
  queryParams.pageSize = limit
  fetchData()
}

// 序号
function indexMethod(index) {
  return (queryParams.pageNo - 1) * queryParams.pageSize + index + 1
}

// 查看详情
function handleDetail(row) {
  router.push(`/user/detail/${row.id}`)
}

// 编辑
function handleEdit(row) {
  router.push({ path: `/user/detail/${row.id}`, query: { mode: 'edit' } })
}

// 切换状态
async function handleToggleStatus(row) {
  const newStatus = row.status === 1 ? 0 : 1
  const action = newStatus === 0 ? '禁用' : '启用'
  
  try {
    await ElMessageBox.confirm(`确定要${action}该用户吗？`, '提示', {
      type: 'warning'
    })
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

// 删除
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定要删除该用户吗？此操作不可逆！', '警告', {
      type: 'warning'
    })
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
