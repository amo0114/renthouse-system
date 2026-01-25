<template>
  <div class="app-container">
    <el-row :gutter="20">
      <!-- 左侧字典类型列表 -->
      <el-col :span="8">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>字典类型</span>
              <el-button type="primary" size="small" :icon="Plus" @click="handleAddType">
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
          >
            <el-table-column prop="name" label="字典名称" />
            <el-table-column prop="code" label="字典编码" width="130" />
            <el-table-column label="操作" width="120" align="center">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click.stop="handleEditType(row)">
                  编辑
                </el-button>
                <el-button link type="danger" size="small" @click.stop="handleDeleteType(row)">
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- 右侧字典项列表 -->
      <el-col :span="16">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>字典项 {{ currentType ? `【${currentType.name}】` : '' }}</span>
              <el-button 
                type="primary" 
                size="small" 
                :icon="Plus" 
                :disabled="!currentType"
                @click="handleAddItem"
              >
                新增
              </el-button>
            </div>
          </template>
          
          <el-table v-loading="itemLoading" :data="itemList" border stripe>
            <el-table-column prop="name" label="名称" />
            <el-table-column prop="value" label="值" width="120" />
            <el-table-column prop="sort" label="排序" width="80" align="center" />
            <el-table-column prop="status" label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
                  {{ row.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" show-overflow-tooltip />
            <el-table-column label="操作" width="120" align="center">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="handleEditItem(row)">
                  编辑
                </el-button>
                <el-button link type="danger" size="small" @click="handleDeleteItem(row)">
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <!-- 字典类型编辑对话框 -->
    <el-dialog 
      v-model="typeDialogVisible" 
      :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" 
      width="450px"
    >
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="80px">
        <el-form-item label="字典名称" prop="name">
          <el-input v-model="typeForm.name" placeholder="请输入字典名称" />
        </el-form-item>
        <el-form-item label="字典编码" prop="code">
          <el-input v-model="typeForm.code" placeholder="请输入字典编码" :disabled="!!typeForm.id" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="typeForm.sort" :min="0" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="typeForm.remark" type="textarea" :rows="2" placeholder="请输入备注" />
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
      width="450px"
    >
      <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-width="80px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="itemForm.name" placeholder="请输入名称" />
        </el-form-item>
        <el-form-item label="值" prop="value">
          <el-input v-model="itemForm.value" placeholder="请输入值" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="itemForm.sort" :min="0" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="itemForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="itemForm.remark" type="textarea" :rows="2" placeholder="请输入备注" />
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
import { Plus } from '@element-plus/icons-vue'
import { getDictPage, addDict, updateDict, deleteDict, getDictByCode } from '@/api/dict'

// 字典类型
const typeLoading = ref(false)
const typeList = ref([])
const currentType = ref(null)

// 字典项
const itemLoading = ref(false)
const itemList = ref([])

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
    const res = await getDictPage({ parentId: 0, page: 1, size: 100 })
    typeList.value = res.data?.list || []
  } catch (error) {
    console.error('获取字典类型失败:', error)
  } finally {
    typeLoading.value = false
  }
}

// 选择字典类型
async function handleTypeChange(row) {
  currentType.value = row
  if (row) {
    await fetchItemList(row.id)
  } else {
    itemList.value = []
  }
}

// 获取字典项列表
async function fetchItemList(parentId) {
  itemLoading.value = true
  try {
    const res = await getDictPage({ parentId, page: 1, size: 100 })
    itemList.value = res.data?.list || []
  } catch (error) {
    console.error('获取字典项失败:', error)
  } finally {
    itemLoading.value = false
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
  await ElMessageBox.confirm('删除该字典类型将同时删除其下所有字典项，确定删除吗？', '警告', {
    type: 'warning'
  })
  
  try {
    await deleteDict(row.id)
    ElMessage.success('删除成功')
    if (currentType.value?.id === row.id) {
      currentType.value = null
      itemList.value = []
    }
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
      await updateDict(typeForm.id, data)
      ElMessage.success('修改成功')
    } else {
      await addDict(data)
      ElMessage.success('新增成功')
    }
    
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
  await ElMessageBox.confirm('确定删除该字典项吗？', '提示', {
    type: 'warning'
  })
  
  try {
    await deleteDict(row.id)
    ElMessage.success('删除成功')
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
      await updateDict(itemForm.id, itemForm)
      ElMessage.success('修改成功')
    } else {
      await addDict(itemForm)
      ElMessage.success('新增成功')
    }
    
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
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
