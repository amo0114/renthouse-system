<template>
  <div class="app-container">
    <el-card v-loading="loading" shadow="never">
      <template #header>
        <div class="header">
          <!-- 左侧：用户摘要 -->
          <div class="summary">
            <el-avatar :size="48" :src="detail.avatar">
              {{ (detail.nickname || detail.username || 'U').slice(0, 1).toUpperCase() }}
            </el-avatar>

            <div class="summary-info">
              <div class="summary-title">
                <span class="username">{{ detail.nickname || detail.username || '未知用户' }}</span>
                <el-tag size="small" :type="roleMap[detail.role]?.type || 'info'">
                  {{ roleMap[detail.role]?.text || '未知角色' }}
                </el-tag>
                <el-tag size="small" :type="userStatusMap[detail.status]?.type || 'info'">
                  {{ userStatusMap[detail.status]?.text || '未知状态' }}
                </el-tag>
              </div>
              <div class="summary-meta">
                @{{ detail.username || '-' }}
                <el-divider direction="vertical" />
                {{ detail.mobile ? formatPhone(detail.mobile) : '未绑定手机' }}
              </div>
            </div>
          </div>

          <!-- 右侧：操作 -->
          <el-space>
            <template v-if="isEdit">
              <el-button type="primary" @click="handleSave">保存</el-button>
              <el-button @click="handleCancelEdit">取消</el-button>
            </template>
            <template v-else>
              <el-button
                v-if="canEdit"
                type="primary"
                plain
                @click="enterEditMode"
              >
                编辑信息
              </el-button>
              <el-button
                :type="detail.status === 1 ? 'danger' : 'success'"
                plain
                :disabled="!detail.id || detail.role === 1"
                @click="handleToggleStatus"
              >
                {{ detail.status === 1 ? '禁用账号' : '启用账号' }}
              </el-button>
              <el-button @click="goBack">返回</el-button>
            </template>
          </el-space>
        </div>
      </template>

      <!-- 编辑模式 -->
      <div v-if="isEdit" class="edit-form">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
          <section class="section">
            <h4 class="section-title">基础信息</h4>
            <el-row :gutter="20">
              <el-col :span="12">
                <el-form-item label="用户名" prop="username">
                  <el-input v-model="form.username" disabled placeholder="用户名不可修改" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="昵称" prop="nickname">
                  <el-input v-model="form.nickname" placeholder="请输入昵称" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="性别" prop="gender">
                  <el-select v-model="form.gender" placeholder="请选择性别" style="width: 100%">
                    <el-option label="未知" :value="0" />
                    <el-option label="男" :value="1" />
                    <el-option label="女" :value="2" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="角色" prop="role">
                   <el-select v-model="form.role" disabled placeholder="角色不可修改" style="width: 100%">
                     <el-option label="管理员" :value="1" />
                     <el-option label="房东" :value="2" />
                     <el-option label="租客" :value="3" />
                   </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item label="头像" prop="avatar">
                  <el-upload
                    class="avatar-uploader"
                    action="#"
                    :show-file-list="false"
                    :http-request="handleAvatarUpload"
                    :before-upload="beforeAvatarUpload"
                  >
                    <img v-if="form.avatar" :src="form.avatar" class="avatar" />
                    <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
                  </el-upload>
                </el-form-item>
              </el-col>
            </el-row>
          </section>

          <section class="section">
            <h4 class="section-title">身份与联系方式</h4>
            <el-row :gutter="20">
              <el-col :span="12">
                <el-form-item label="真实姓名" prop="realName">
                  <el-input v-model="form.realName" placeholder="请输入真实姓名" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="身份证号" prop="idCard">
                  <el-input v-model="form.idCard" disabled placeholder="身份证号不可修改" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="手机号" prop="mobile">
                  <el-input v-model="form.mobile" placeholder="请输入手机号" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="邮箱" prop="email">
                  <el-input v-model="form.email" placeholder="请输入邮箱" />
                </el-form-item>
              </el-col>
            </el-row>
          </section>
        </el-form>
      </div>

      <template v-else-if="detail.id">
        <!-- 基础信息 -->
        <section class="section">
          <h4 class="section-title">基础信息</h4>
          <el-descriptions :column="3" border>
            <el-descriptions-item label="用户名">{{ detail.username || '-' }}</el-descriptions-item>
            <el-descriptions-item label="昵称">{{ detail.nickname || '-' }}</el-descriptions-item>
            <el-descriptions-item label="性别">{{ genderMap[detail.gender] || '未知' }}</el-descriptions-item>
            <el-descriptions-item label="角色">
              <el-tag size="small" :type="roleMap[detail.role]?.type || 'info'">
                {{ roleMap[detail.role]?.text || '未知角色' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag size="small" :type="userStatusMap[detail.status]?.type || 'info'">
                {{ userStatusMap[detail.status]?.text || '未知状态' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="头像">
              <el-avatar v-if="detail.avatar" :size="40" :src="detail.avatar" />
              <span v-else class="text-muted">未设置</span>
            </el-descriptions-item>
          </el-descriptions>
        </section>

        <!-- 身份与联系方式 -->
        <section class="section">
          <h4 class="section-title">身份与联系方式</h4>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="真实姓名">{{ detail.realName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="身份证号">
              {{ detail.idCard ? formatIdCard(detail.idCard) : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="手机号">
              {{ detail.mobile ? formatPhone(detail.mobile) : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detail.email || '-' }}</el-descriptions-item>
          </el-descriptions>
        </section>

        <!-- 安全与审计 -->
        <section class="section">
          <h4 class="section-title">安全与审计</h4>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="最后登录IP">{{ detail.lastLoginIp || '-' }}</el-descriptions-item>
            <el-descriptions-item label="最后登录时间">
              {{ formatDateTime(detail.lastLoginTime) }}
            </el-descriptions-item>
            <el-descriptions-item label="注册时间">
              {{ formatDateTime(detail.createTime) }}
            </el-descriptions-item>
            <el-descriptions-item label="更新时间">
              {{ formatDateTime(detail.updateTime) }}
            </el-descriptions-item>
          </el-descriptions>
        </section>
      </template>

      <el-empty v-else-if="!loading" description="暂无数据" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getUserDetail, updateUserStatus, updateUser } from '@/api/user'
import { uploadFile } from '@/api/file'
import { formatDateTime, roleMap, userStatusMap, formatPhone, formatIdCard } from '@/utils/format'
import { useUserStore } from '@/stores/user'
import { useAppStore } from '@/stores/app'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const appStore = useAppStore()

const loading = ref(false)
const mode = ref('view')
const formRef = ref(null)

const detail = ref({
  id: null,
  avatar: '',
  username: '',
  nickname: '',
  gender: 0,
  role: null,
  status: 1,
  realName: '',
  idCard: '',
  mobile: '',
  email: '',
  lastLoginIp: '',
  lastLoginTime: null,
  createTime: null,
  updateTime: null
})

const form = ref({})

const genderMap = { 0: '未知', 1: '男', 2: '女' }

const rules = {
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  mobile: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

const isEdit = computed(() => mode.value === 'edit')
const canEdit = computed(() => {
  // 管理员不能编辑其他管理员，但可以编辑自己
  if (detail.value.role === 1 && detail.value.id !== userStore.userInfo.id) {
    return false
  }
  return true
})

async function fetchDetail() {
  loading.value = true
  try {
    const res = await getUserDetail(route.params.id)
    detail.value = res.data || {}
    
    // Check permission if entered edit mode directly via URL
    if (mode.value === 'edit' && !canEdit.value) {
      ElMessage.warning('无权编辑该管理员信息')
      mode.value = 'view'
      router.replace({ query: {} })
    }
    
    // Init form
    if (isEdit.value) {
      initForm()
    }
  } catch (error) {
    console.error('获取用户详情失败:', error)
  } finally {
    loading.value = false
  }
}

function initForm() {
  form.value = JSON.parse(JSON.stringify(detail.value))
}

function enterEditMode() {
  mode.value = 'edit'
  initForm()
}

function handleCancelEdit() {
  mode.value = 'view'
  if (route.query.mode === 'edit') {
    // 从列表“编辑”入口进入时，取消回列表
    goBack()
    return
  }
  // 从“查看”进入详情后再编辑，取消回详情视图
  router.replace({ query: {} })
}

async function handleSave() {
  if (!formRef.value) return
  
  await formRef.value.validate(async (valid) => {
    if (valid) {
      try {
        // 构造提交数据，只提取允许修改的字段，避免传输敏感信息(如idCard)和审计信息
        const submitData = {
          id: form.value.id,
          nickname: form.value.nickname,
          gender: form.value.gender,
          avatar: form.value.avatar,
          realName: form.value.realName,
          mobile: form.value.mobile,
          email: form.value.email
        }

        await updateUser(submitData)
        ElMessage.success('保存成功')
        mode.value = 'view'
        if (route.query.mode === 'edit') {
           // Clear the query parameter but stay on the page
           router.replace({ query: {} })
        }
        fetchDetail()
      } catch (error) {
        console.error('保存失败:', error)
      }
    }
  })
}

// 图片压缩与格式化 V2.0（增加尺寸限制与性能优化）
function compressImage(file) {
  return new Promise((resolve, reject) => {
    // 1. 限制最大尺寸 (头像场景 800px 足够)
    const MAX_WIDTH = 800
    const MAX_HEIGHT = 800
    
    const reader = new FileReader()
    reader.readAsDataURL(file)
    reader.onload = (e) => {
      const img = new Image()
      img.src = e.target.result
      img.onload = () => {
        // 2. 计算缩放比例
        let width = img.width
        let height = img.height
        
        if (width > MAX_WIDTH || height > MAX_HEIGHT) {
          const ratio = Math.min(MAX_WIDTH / width, MAX_HEIGHT / height)
          width = Math.round(width * ratio)
          height = Math.round(height * ratio)
        }

        // 3. 创建 Canvas
        const canvas = document.createElement('canvas')
        const ctx = canvas.getContext('2d')
        canvas.width = width
        canvas.height = height

        // 4. 绘制白色背景（防止透明图变黑）
        ctx.fillStyle = '#fff'
        ctx.fillRect(0, 0, canvas.width, canvas.height)
        
        // 5. 绘制图片（平滑缩放）
        ctx.imageSmoothingEnabled = true
        ctx.imageSmoothingQuality = 'high'
        ctx.drawImage(img, 0, 0, width, height)
        
        // 6. 导出压缩后的 JPEG
        canvas.toBlob((blob) => {
          if (blob) {
            // 检查压缩后大小 (例如限制在 500KB 以内)
            if (blob.size > 500 * 1024) {
              // 如果还是太大，可以考虑降低 quality 参数再次压缩，这里简单处理
              console.warn('压缩后图片仍较大:', (blob.size / 1024).toFixed(2), 'KB')
            }

            // 保持原文件名，但后缀改为 .jpg
            const newName = file.name.replace(/\.[^.]+$/, '.jpg')
            const newFile = new File([blob], newName, { type: 'image/jpeg' })
            resolve(newFile)
          } else {
            reject(new Error('图片转换失败'))
          }
        }, 'image/jpeg', 0.85) // 质量系数 0.85，平衡画质与体积
      }
      img.onerror = (err) => reject(err)
    }
    reader.onerror = (err) => reject(err)
  })
}

// 头像上传
async function handleAvatarUpload(options) {
  const { file } = options
  try {
    // 上传前先进行格式标准化
    const normalizedFile = await compressImage(file)
    
    const res = await uploadFile({
      file: normalizedFile,
      businessType: 'USER_AVATAR'
    })
    form.value.avatar = res.data.fullUrl
    ElMessage.success('上传成功')
  } catch (error) {
    console.error('上传失败:', error)
    ElMessage.error('上传失败，请尝试更换图片')
  }
}

function beforeAvatarUpload(rawFile) {
  // 允许的输入格式（浏览器支持的即可，后续都会转 JPG）
  const allowedTypes = ['image/jpeg', 'image/png', 'image/webp', 'image/gif', 'image/bmp']
  
  if (!allowedTypes.includes(rawFile.type)) {
    ElMessage.error('不支持的图片格式!')
    return false
  } else if (rawFile.size / 1024 / 1024 > 10) {
    // 允许上传大图（如 10MB），前端压缩后再传给后端
    ElMessage.error('原图大小不能超过 10MB!')
    return false
  }
  return true
}

async function handleToggleStatus() {
  const newStatus = detail.value.status === 1 ? 0 : 1
  const action = newStatus === 0 ? '禁用' : '启用'

  try {
    await ElMessageBox.confirm(`确定要${action}该用户吗？`, '提示', { type: 'warning' })
    await updateUserStatus(detail.value.id, newStatus)
    ElMessage.success(`${action}成功`)
    fetchDetail()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('操作失败:', error)
    }
  }
}

function goBack() {
  // 关闭当前标签页
  appStore.delVisitedView(route)
  appStore.delCachedView(route)
  router.push('/user/index')
}

onMounted(() => {
  if (route.query.mode === 'edit') {
    mode.value = 'edit'
  }
  fetchDetail()
})
</script>

<style scoped>
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.summary {
  display: flex;
  align-items: center;
  gap: 20px;
}

.summary-info {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.summary-title {
  display: flex;
  align-items: center;
  gap: 12px;
}

.username {
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.5px;
}

.summary-meta {
  font-size: 14px;
  color: var(--el-text-color-secondary);
}

.section {
  margin-bottom: 32px;
  background: var(--el-bg-color);
  padding: 24px;
  border-radius: 16px;
  border: 1px solid rgba(0, 0, 0, 0.04);
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.02);
}

.dark .section {
  border-color: rgba(255, 255, 255, 0.05);
}

.section:last-child {
  margin-bottom: 0;
}

.text-muted {
  color: var(--el-text-color-placeholder);
}

.edit-form {
  max-width: 800px;
}

.avatar-uploader .avatar {
  width: 120px;
  height: 120px;
  display: block;
  object-fit: cover;
  border-radius: 12px;
  box-shadow: 0 4px 12px rgba(0,0,0,0.05);
}

.avatar-uploader .el-upload {
  border: 1px dashed var(--el-border-color);
  border-radius: 12px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: var(--el-transition-duration-fast);
}

.avatar-uploader .el-upload:hover {
  border-color: var(--el-color-primary);
  background-color: rgba(0, 113, 227, 0.02);
}

.el-icon.avatar-uploader-icon {
  font-size: 28px;
  color: #8c939d;
  width: 120px;
  height: 120px;
  text-align: center;
}
</style>
