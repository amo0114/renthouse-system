<template>
  <div class="app-container">
    <el-card v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>合同详情</span>
          <el-button @click="goBack">返回</el-button>
        </div>
      </template>

      <!-- 基本信息 -->
      <div class="section-title">基本信息</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="合同编号">
          {{ detail.contractNo }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="agreementStatusMap[detail.statusCode]?.type">
            {{ agreementStatusMap[detail.statusCode]?.text || detail.statusText || detail.status || '-' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="月租金">
          <span class="price-text">¥{{ detail.rentMoney }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="押金">
          ¥{{ detail.depositMoney || 0 }}
        </el-descriptions-item>
        <el-descriptions-item label="付款方式">
          {{ detail.payMethod || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="每月付款日">
          每月{{ detail.payDay || 1 }}日
        </el-descriptions-item>
        <el-descriptions-item label="租期开始">
          {{ formatDate(detail.startDate) }}
        </el-descriptions-item>
        <el-descriptions-item label="租期结束">
          {{ formatDate(detail.endDate) }}
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">
          {{ formatDateTime(detail.createTime) }}
        </el-descriptions-item>
        <el-descriptions-item label="更新时间">
          {{ formatDateTime(detail.updateTime) }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 房源信息 -->
      <div class="section-title">房源信息</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="房源标题" :span="2">
          {{ detail.houseTitle || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="房源地址" :span="2">
          {{ detail.houseAddress || '-' }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 签约方信息 -->
      <div class="section-title">签约方信息</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="房东">
          {{ detail.landlordName || detail.landlordUsername || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="房东签名时间">
          {{ formatDateTime(detail.landlordSignTime) }}
        </el-descriptions-item>
        <el-descriptions-item label="租客">
          {{ detail.tenantName || detail.tenantUsername || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="租客签名时间">
          {{ formatDateTime(detail.tenantSignTime) }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 解约信息 -->
      <template v-if="detail.statusCode === 5">
        <div class="section-title">解约信息</div>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="解约原因" :span="2">
            {{ detail.terminateReason || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="解约时间">
            {{ formatDateTime(detail.terminateTime) }}
          </el-descriptions-item>
        </el-descriptions>
      </template>

      <!-- 合同内容 -->
      <template v-if="detail.content">
        <div class="section-title">合同内容</div>
        <div class="contract-content" v-html="detail.content"></div>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getAgreementDetail } from '@/api/agreement'
import { formatDate, formatDateTime, agreementStatusMap } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const detail = ref({})

async function fetchDetail() {
  loading.value = true
  try {
    const res = await getAgreementDetail(route.params.id)
    detail.value = res.data || {}
  } catch (error) {
    // Error already handled by request.js interceptor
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

.section-title {
  font-size: 16px;
  font-weight: bold;
  margin: 25px 0 15px;
  padding-left: 10px;
  border-left: 3px solid #409eff;
  
  &:first-of-type {
    margin-top: 0;
  }
}

.contract-content {
  padding: 20px;
  background-color: #fafafa;
  border-radius: 4px;
  line-height: 1.8;
  
  .dark & {
    background-color: #262727;
  }
}
</style>
