<template>
  <div class="app-container">
    <el-card v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>用户详情</span>
          <el-button @click="goBack">返回</el-button>
        </div>
      </template>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="用户名">
          {{ detail.username }}
        </el-descriptions-item>
        <el-descriptions-item label="昵称">
          {{ detail.nickname || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="手机号">
          {{ detail.mobile || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="邮箱">
          {{ detail.email || '-' }}
        </el-descriptions-item>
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
        <el-descriptions-item label="性别">
          {{ genderMap[detail.gender] }}
        </el-descriptions-item>
        <el-descriptions-item label="真实姓名">
          {{ detail.realName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="身份证号">
          {{ detail.idCard || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="头像">
          <el-avatar v-if="detail.avatar" :src="detail.avatar" :size="60" />
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="最后登录时间">
          {{ formatDateTime(detail.lastLoginTime) }}
        </el-descriptions-item>
        <el-descriptions-item label="最后登录IP">
          {{ detail.lastLoginIp || '-' }}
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
</style>
