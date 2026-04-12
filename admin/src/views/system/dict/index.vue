<template>
  <div class="app-container">
    <el-row :gutter="16">
      <!-- 左侧字典类型列表 -->
      <el-col :span="10">
        <el-card shadow="never" class="dict-card">
          <template #header>
            <div class="card-header">
              <div class="card-title">
                <el-icon class="title-icon"><Collection /></el-icon>
                <span>字典类型</span>
              </div>
              <el-button type="primary" :icon="Plus" @click="handleAddType">
                新增
              </el-button>
            </div>
          </template>
          
          <el-table
            v-loading="typeLoading"
            :data="typeList"
            border
            stripe
            highlight-current-row
            @current-change="handleTypeChange"
            class="dict-table"
          >
            <el-table-column prop="name" label="字典名称" min-width="120" />
            <el-table-column prop="code" label="字典编码" min-width="120" show-overflow-tooltip />
            <el-table-column prop="sort" label="排序" width="70" align="center" />
            <el-table-column label="操作" width="120" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" :icon="Edit" @click.stop="handleEditType(row)" />
                <el-button link type="danger" :icon="Delete" @click.stop="handleDeleteType(row)" />
              </template>
            </el-table-column>
          </el-table>
          <Pagination
            :total="typeTotal"
            :page="typePageNo"
            :limit="typePageSize"
            @pagination="handleTypePagination"
            :page-sizes="[10, 20, 50]"
            layout="total, prev, pager, next"
            class="compact-pagination"
          />
        </el-card>
      </el-col>

      <!-- 右侧字典项列表 -->
      <el-col :span="14">
        <el-card shadow="never" class="dict-card">
          <template #header>
            <div class="card-header">
              <div class="card-title">
                <el-icon class="title-icon"><List /></el-icon>
                <span>字典项</span>
                <el-tag v-if="currentType" type="info" class="current-tag">
                  {{ currentType.name }}
                </el-tag>
              </div>
              <el-button 
                type="primary" 
                :icon="Plus" 
                :disabled="!currentType"
                @click="handleAddItem"
              >
                新增
              </el-button>
            </div>
          </template>
          
          <el-empty v-if="!currentType" description="请先选择左侧字典类型" :image-size="80" />
          <el-table 
            v-else
            v-loading="itemLoading" 
            :data="itemList" 
            border 
            stripe
            class="dict-table"
          >
            <el-table-column prop="name" label="名称" min-width="120" />
            <el-table-column prop="value" label="值" min-width="100" show-overflow-tooltip />
            <el-table-column prop="sort" label="排序" width="70" align="center" />
            <el-table-column prop="status" label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
                  {{ row.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
            <el-table-column label="操作" width="120" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" :icon="Edit" @click="handleEditItem(row)" />
                <el-button link type="danger" :icon="Delete" @click="handleDeleteItem(row)" />
              </template>
            </el-table-column>
          </el-table>
          <Pagination
            v-if="currentType"
            :total="itemTotal"
            :page="itemPageNo"
            :limit="itemPageSize"
            layout-mode="full"
            :show-info="false"
            layout="total, prev, pager, next"
            class="compact-pagination"
            @pagination="handleItemPagination"
          />
        </el-card>
      </el-col>
    </el-row>

    <!-- 字典类型编辑对话框 -->
    <el-dialog 
      v-model="typeDialogVisible" 
      :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" 
      width="480px"
      destroy-on-close
    >
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="90px">
        <el-form-item label="字典名称" prop="name">
          <el-input v-model="typeForm.name" placeholder="请输入字典名称" />
        </el-form-item>
        <el-form-item label="字典编码" prop="code">
          <el-input 
            v-model="typeForm.code" 
            placeholder="请输入字典编码" 
            :disabled="!!typeForm.id" 
          />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="typeForm.sort" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input 
            v-model="typeForm.remark" 
            type="textarea" 
            :rows="3" 
            placeholder="请输入备注" 
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitTypeForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 字典项编辑对话框 -->
    <el-dialog 
      v-model="itemDialogVisible" 
      :title="itemForm.id ? '编辑字典项' : '新增字典项'" 
      width="480px"
      destroy-on-close
    >
      <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-width="90px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="itemForm.name" placeholder="请输入名称" />
        </el-form-item>
        <el-form-item label="值" prop="value">
          <el-input v-model="itemForm.value" placeholder="请输入值" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="itemForm.sort" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="itemForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input 
            v-model="itemForm.remark" 
            type="textarea" 
            :rows="3" 
            placeholder="请输入备注" 
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitItemForm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Edit, Delete, Collection, List } from '@element-plus/icons-vue'
import { getDictPage, addDictType, addDictItem, updateDict, deleteDict } from '@/api/dict'
import { clearDictCache } from '@/hooks/useDict'
import Pagination from '@/components/Pagination/index.vue'

// 字典类型
const typeLoading = ref(false)
const typeList = ref([])
const currentType = ref(null)
const typeTotal = ref(0)
const typePageNo = ref(1)
const typePageSize = ref(20)

// 字典项
const itemLoading = ref(false)
const itemList = ref([])
const itemTotal = ref(0)
const itemPageNo = ref(1)
const itemPageSize = ref(20)

// 类型编辑
const typeDialogVisible = ref(false)
const typeFormRef = ref()
const typeForm = reactive({
  id: null,
  name: '',
  code: '',
  sort: 0,
  remark: ''
})
const typeRules = {
  name: [{ required: true, message: '请输入字典名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入字典编码', trigger: 'blur' }]
}

// 字典项编辑
const itemDialogVisible = ref(false)
const itemFormRef = ref()
const itemForm = reactive({
  id: null,
  parentId: null,
  name: '',
  value: '',
  code: '',
  sort: 0,
  status: 1,
  remark: ''
})
const itemRules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  value: [{ required: true, message: '请输入值', trigger: 'blur' }]
}

const submitLoading = ref(false)

// 获取字典类型列表
async function fetchTypeList() {
  typeLoading.value = true
  try {
    const res = await getDictPage({ parentId: 0, pageNo: typePageNo.value, pageSize: typePageSize.value })
    typeList.value = res.data?.records || []
    typeTotal.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取字典类型失败:', error)
  } finally {
    typeLoading.value = false
  }
}

function handleTypePagination({ page, limit }) {
  typePageNo.value = page
  typePageSize.value = limit
  fetchTypeList()
}

// 选择字典类型
async function handleTypeChange(row) {
  currentType.value = row
  itemPageNo.value = 1
  if (row) {
    await fetchItemList(row.id)
  } else {
    itemList.value = []
    itemTotal.value = 0
  }
}

// 获取字典项列表
async function fetchItemList(parentId) {
  itemLoading.value = true
  try {
    const res = await getDictPage({ parentId, pageNo: itemPageNo.value, pageSize: itemPageSize.value })
    itemList.value = res.data?.records || []
    itemTotal.value = Number(res.data?.total) || 0
  } catch (error) {
    console.error('获取字典项失败:', error)
  } finally {
    itemLoading.value = false
  }
}

function handleItemPagination({ page, limit }) {
  itemPageNo.value = page
  itemPageSize.value = limit
  if (currentType.value) {
    fetchItemList(currentType.value.id)
  }
}

// 新增字典类型
function handleAddType() {
  Object.assign(typeForm, {
    id: null,
    name: '',
    code: '',
    sort: 0,
    remark: ''
  })
  typeDialogVisible.value = true
}

// 编辑字典类型
function handleEditType(row) {
  Object.assign(typeForm, {
    id: row.id,
    name: row.name,
    code: row.code,
    sort: row.sort || 0,
    remark: row.remark || ''
  })
  typeDialogVisible.value = true
}

// 删除字典类型
async function handleDeleteType(row) {
  try {
    await ElMessageBox.confirm('删除该字典类型将同时删除其下所有字典项，确定删除吗？', '警告', {
      type: 'warning'
    })
  } catch {
    return
  }
  
  try {
    await deleteDict(row.id)
    ElMessage.success('删除成功')
    if (currentType.value?.id === row.id) {
      currentType.value = null
      itemList.value = []
      itemTotal.value = 0
    }
    // 清除该字典缓存
    clearDictCache(row.code)
    fetchTypeList()
  } catch (error) {
    console.error('删除失败:', error)
  }
}

// 提交字典类型表单
async function submitTypeForm() {
  await typeFormRef.value.validate()
  
  submitLoading.value = true
  try {
    const data = {
      ...typeForm,
      parentId: 0
    }
    
    if (typeForm.id) {
      await updateDict(data)
      ElMessage.success('修改成功')
    } else {
      await addDictType(data)
      ElMessage.success('新增成功')
    }
    
    // 清除该字典缓存
    clearDictCache(typeForm.code)
    
    typeDialogVisible.value = false
    fetchTypeList()
  } catch (error) {
    console.error('提交失败:', error)
  } finally {
    submitLoading.value = false
  }
}

// 新增字典项
function handleAddItem() {
  Object.assign(itemForm, {
    id: null,
    parentId: currentType.value.id,
    name: '',
    value: '',
    code: currentType.value.code,
    sort: 0,
    status: 1,
    remark: ''
  })
  itemDialogVisible.value = true
}

// 编辑字典项
function handleEditItem(row) {
  Object.assign(itemForm, {
    id: row.id,
    parentId: row.parentId,
    name: row.name,
    value: row.value,
    code: row.code,
    sort: row.sort || 0,
    status: row.status,
    remark: row.remark || ''
  })
  itemDialogVisible.value = true
}

// 删除字典项
async function handleDeleteItem(row) {
  try {
    await ElMessageBox.confirm('确定删除该字典项吗？', '提示', {
      type: 'warning'
    })
  } catch {
    return
  }
  
  try {
    await deleteDict(row.id)
    ElMessage.success('删除成功')
    // 清除该字典缓存
    clearDictCache(currentType.value.code)
    fetchItemList(currentType.value.id)
  } catch (error) {
    console.error('删除失败:', error)
  }
}

// 提交字典项表单
async function submitItemForm() {
  await itemFormRef.value.validate()
  
  submitLoading.value = true
  try {
    if (itemForm.id) {
      await updateDict(itemForm)
      ElMessage.success('修改成功')
    } else {
      await addDictItem(itemForm)
      ElMessage.success('新增成功')
    }
    
    // 清除该字典缓存
    clearDictCache(currentType.value.code)
    
    itemDialogVisible.value = false
    fetchItemList(currentType.value.id)
  } catch (error) {
    console.error('提交失败:', error)
  } finally {
    submitLoading.value = false
  }
}

onMounted(() => {
  fetchTypeList()
})
</script>

<style lang="scss" scoped>
.dict-card {
  height: calc(100vh - 140px);
  display: flex;
  flex-direction: column;
  
  :deep(.el-card__header) {
    padding: 16px 20px;
    border-bottom: 1px solid var(--el-border-color-light);
  }
  
  :deep(.el-card__body) {
    flex: 1;
    overflow: auto;
    padding: 16px;
  }
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 500;
  color: var(--el-text-color-primary);
  
  .title-icon {
    font-size: 18px;
    color: var(--el-color-primary);
  }
}

.current-tag {
  margin-left: 8px;
}

.dict-table {
  width: 100%;
  
  :deep(.el-table__row) {
    cursor: pointer;
  }
  
  :deep(.current-row) {
    background-color: var(--el-color-primary-light-9) !important;
  }
}

.compact-pagination {
  padding: 12px 0 0;
  display: flex;
  justify-content: flex-end;
  border-top: 1px solid var(--el-border-color-light);
}
</style>
