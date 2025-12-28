<template>
  <div class="app-container">
    <el-card v-loading="loading">
      <template #header>
        <div class="card-header">
          <span class="header-title">用户详情</span>
          <el-button @click="goBack">返回列表</el-button>
        </div>
      </template>

      <!-- 基础信息 -->
      <div class="section-title">基础信息</div>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="头像" :rowspan="2" width="120px" align="center">
          <el-image 
            v-if="detail.avatar" 
            :src="detail.avatar" 
            :preview-src-list="[detail.avatar]"
            fit="cover"
            style="width: 80px; height: 80px; border-radius: 50%"
          />
          <span v-else>未设置</span>
        </el-descriptions-item>
        <el-descriptions-item label="用户名">{{ detail.username }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ detail.nickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="性别">{{ genderMap[detail.gender] }}</el-descriptions-item>
        <el-descriptions-item label="角色">
          <el-tag :type="roleMap[detail.role]?.type">
            {{ roleMap[detail.role]?.text }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="userStatusMap[detail.status]?.type">
            {{ userStatusMap[detail.status]?.text }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <!-- 身份与联系方式 -->
      <div class="section-title mt-20">身份与联系方式</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="真实姓名">{{ detail.realName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="身份证号">{{ detail.idCard || '-' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ detail.mobile || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ detail.email || '-' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 安全与审计 -->
      <div class="section-title mt-20">安全与审计</div>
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
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getUserDetail } from '@/api/user'
import { formatDateTime, roleMap, userStatusMap } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const detail = ref({})

const genderMap = {
  0: '未知',
  1: '男',
  2: '女'
}

async function fetchDetail() {
  loading.value = true
  try {
    const res = await getUserDetail(route.params.id)
    detail.value = res.data || {}
  } catch (error) {
    console.error('获取用户详情失败:', error)
  } finally {
    loading.value = false
  }
}

function goBack() {
  router.go(-1)
}

onMounted(() => {
  fetchDetail()
})
</script>

<style lang="scss" scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-title {
  font-size: 18px;
  font-weight: bold;
}

.section-title {
  font-size: 16px;
  font-weight: bold;
  margin-bottom: 15px;
  border-left: 4px solid #409eff;
  padding-left: 10px;
  color: #303133;
}

.mt-20 {
  margin-top: 24px;
}
</style>
