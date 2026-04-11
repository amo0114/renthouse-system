<template>
  <div class="app-container">
    <el-card v-loading="loading" shadow="never" class="premium-card">
      <!-- 头部：标题与状态 -->
      <template #header>
        <div class="doc-header">
          <div class="doc-title-wrapper">
            <el-icon class="doc-icon"><Document /></el-icon>
            <div class="doc-title-text">
              <h2 class="title">租赁合同 #{{ detail.contractNo || '-' }}</h2>
              <span class="subtitle">System Agreement Record</span>
            </div>
            <el-tag 
              :type="agreementStatusMap[detail.statusCode]?.type" 
              class="status-tag"
              effect="dark"
              round
            >
              {{ agreementStatusMap[detail.statusCode]?.text || detail.statusText || detail.status || '-' }}
            </el-tag>
          </div>
          <el-button @click="goBack" plain>返回</el-button>
        </div>
      </template>

      <!-- 核心条款区 (Banner) -->
      <div class="core-terms-banner">
        <div class="term-item">
          <div class="term-label">月租金</div>
          <div class="term-value price">¥{{ detail.rentMoney || 0 }}</div>
        </div>
        <el-divider direction="vertical" class="term-divider" />
        <div class="term-item">
          <div class="term-label">押金金额</div>
          <div class="term-value">¥{{ detail.depositMoney || 0 }}</div>
        </div>
        <el-divider direction="vertical" class="term-divider" />
        <div class="term-item">
          <div class="term-label">付款方式</div>
          <div class="term-value">{{ detail.payMethod || '-' }}</div>
        </div>
        <el-divider direction="vertical" class="term-divider" />
        <div class="term-item">
          <div class="term-label">租赁期限</div>
          <div class="term-value date-range">
            {{ formatDate(detail.startDate) }} <span class="to">至</span> {{ formatDate(detail.endDate) }}
          </div>
        </div>
      </div>

      <!-- 分块信息展示 -->
      <div class="doc-body">
        <el-row :gutter="24">
          <!-- 左侧：关联信息 -->
          <el-col :xs="24" :lg="10">
            <!-- 签约方卡片 -->
            <div class="info-section">
              <h3 class="section-title">签约方信息</h3>
              <div class="parties-card">
                <div class="party-block">
                  <div class="party-role landlord">出租方 (甲方)</div>
                  <div class="party-name">{{ detail.landlordName || detail.landlordUsername || '-' }}</div>
                  <div class="party-time">
                    <el-icon><Clock /></el-icon>
                    {{ detail.landlordSignTime ? formatDateTime(detail.landlordSignTime) : '等待签署' }}
                  </div>
                </div>
                <div class="party-vs">
                  <el-icon><Connection /></el-icon>
                </div>
                <div class="party-block">
                  <div class="party-role tenant">承租方 (乙方)</div>
                  <div class="party-name">{{ detail.tenantName || detail.tenantUsername || '-' }}</div>
                  <div class="party-time">
                    <el-icon><Clock /></el-icon>
                    {{ detail.tenantSignTime ? formatDateTime(detail.tenantSignTime) : '等待签署' }}
                  </div>
                </div>
              </div>
            </div>

            <!-- 房源信息 -->
            <div class="info-section mt-24">
              <h3 class="section-title">关联房源</h3>
              <div class="property-card">
                <div class="property-icon">
                  <el-icon><House /></el-icon>
                </div>
                <div class="property-info">
                  <div class="property-title">{{ detail.houseTitle || '-' }}</div>
                  <div class="property-address">{{ detail.houseAddress || '-' }}</div>
                </div>
              </div>
            </div>

            <!-- 其他元数据 -->
            <div class="info-section mt-24">
              <h3 class="section-title">附加信息</h3>
              <el-descriptions :column="1" class="meta-descriptions">
                <el-descriptions-item label="每月付款日">每月 {{ detail.payDay || 1 }} 日</el-descriptions-item>
                <el-descriptions-item label="合同创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
                <el-descriptions-item label="最近更新时间">{{ formatDateTime(detail.updateTime) }}</el-descriptions-item>
                <template v-if="detail.statusCode === 5">
                  <el-descriptions-item label="解约时间">{{ formatDateTime(detail.terminateTime) }}</el-descriptions-item>
                  <el-descriptions-item label="解约原因">
                    <span class="text-danger">{{ detail.terminateReason || '-' }}</span>
                  </el-descriptions-item>
                </template>
              </el-descriptions>
            </div>
          </el-col>

          <!-- 右侧：合同正文 -->
          <el-col :xs="24" :lg="14">
            <div class="info-section">
              <h3 class="section-title">合同正文</h3>
              <div class="contract-paper">
                <template v-if="detail.content">
                  <div class="paper-content" v-html="detail.content"></div>
                </template>
                <el-empty v-else description="暂无电子合同正文" :image-size="80" />
              </div>
            </div>
          </el-col>
        </el-row>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Document, House, Clock, Connection } from '@element-plus/icons-vue'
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
.premium-card {
  border: none;
  border-radius: 16px;
}

/* 头部样式 */
.doc-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 4px 0;
  
  .doc-title-wrapper {
    display: flex;
    align-items: center;
    gap: 16px;
    
    .doc-icon {
      font-size: 36px;
      color: var(--el-color-primary);
      background: rgba(0, 113, 227, 0.1);
      padding: 12px;
      border-radius: 12px;
      
      .dark & {
        background: rgba(10, 132, 255, 0.15);
      }
    }
    
    .doc-title-text {
      .title {
        margin: 0 0 4px 0;
        font-size: 24px;
        font-weight: 700;
        letter-spacing: -0.5px;
        color: var(--el-text-color-primary);
      }
      
      .subtitle {
        font-size: 13px;
        color: var(--el-text-color-secondary);
        font-family: monospace;
      }
    }
    
    .status-tag {
      margin-left: 8px;
      font-weight: 600;
      padding: 0 16px;
    }
  }
}

/* 核心条款横幅 */
.core-terms-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: var(--el-bg-color-page);
  border-radius: 12px;
  padding: 24px 40px;
  margin-bottom: 32px;
  
  @media (max-width: 768px) {
    flex-direction: column;
    gap: 16px;
    padding: 20px;
    
    .term-divider {
      display: none;
    }
    
    .term-item {
      width: 100%;
      text-align: center;
      border-bottom: 1px dashed var(--el-border-color-lighter);
      padding-bottom: 16px;
      
      &:last-child {
        border-bottom: none;
        padding-bottom: 0;
      }
    }
  }
  
  .term-item {
    display: flex;
    flex-direction: column;
    gap: 8px;
    
    .term-label {
      font-size: 13px;
      color: var(--el-text-color-secondary);
      font-weight: 500;
      text-transform: uppercase;
      letter-spacing: 0.5px;
    }
    
    .term-value {
      font-size: 18px;
      font-weight: 600;
      color: var(--el-text-color-primary);
      
      &.price {
        color: var(--el-color-danger);
        font-size: 24px;
      }
      
      &.date-range {
        font-size: 16px;
        .to {
          color: var(--el-text-color-placeholder);
          margin: 0 8px;
          font-weight: 400;
        }
      }
    }
  }
  
  .term-divider {
    height: 48px;
  }
}

/* 分区样式 */
.doc-body {
  .mt-24 {
    margin-top: 32px;
  }
}

/* 签约方卡片 */
.parties-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--el-bg-color-overlay);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
  padding: 24px;
  
  @media (max-width: 768px) {
    flex-direction: column;
    gap: 24px;
    
    .party-block {
      width: 100%;
      align-items: center;
      text-align: center;
    }
    
    .party-vs {
      margin: 0;
      transform: rotate(90deg);
    }
  }
  
  .party-block {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 8px;
    
    .party-role {
      font-size: 12px;
      font-weight: 600;
      padding: 4px 10px;
      border-radius: 20px;
      display: inline-block;
      width: max-content;
      
      &.landlord {
        background: rgba(52, 199, 89, 0.1);
        color: var(--el-color-success);
      }
      &.tenant {
        background: rgba(0, 113, 227, 0.1);
        color: var(--el-color-primary);
      }
    }
    
    .party-name {
      font-size: 18px;
      font-weight: 600;
      color: var(--el-text-color-primary);
      margin-top: 4px;
    }
    
    .party-time {
      font-size: 13px;
      color: var(--el-text-color-secondary);
      display: flex;
      align-items: center;
      gap: 4px;
    }
  }
  
  .party-vs {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    background: var(--el-bg-color-page);
    display: flex;
    align-items: center;
    justify-content: center;
    color: var(--el-text-color-secondary);
    margin: 0 16px;
    font-size: 18px;
  }
}

/* 房源卡片 */
.property-card {
  display: flex;
  align-items: center;
  gap: 16px;
  background: var(--el-bg-color-overlay);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
  padding: 20px;
  
  .property-icon {
    width: 48px;
    height: 48px;
    border-radius: 10px;
    background: var(--el-bg-color-page);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 24px;
    color: var(--el-text-color-secondary);
  }
  
  .property-info {
    flex: 1;
    
    .property-title {
      font-size: 16px;
      font-weight: 600;
      color: var(--el-text-color-primary);
      margin-bottom: 4px;
    }
    
    .property-address {
      font-size: 13px;
      color: var(--el-text-color-secondary);
    }
  }
}

/* 元数据展示重写 */
:deep(.meta-descriptions) {
  .el-descriptions__label {
    width: 120px;
    color: var(--el-text-color-secondary);
  }
  .el-descriptions__content {
    font-weight: 500;
  }
  .text-danger {
    color: var(--el-color-danger);
  }
}

/* 合同正文纸张效果 */
.contract-paper {
  background: #fdfdfd;
  border: 1px solid #eaeaea;
  border-radius: 8px;
  padding: 40px;
  min-height: 500px;
  box-shadow: inset 0 0 40px rgba(0,0,0,0.01);
  
  .dark & {
    background: #141414;
    border-color: #2c2c2e;
    box-shadow: inset 0 0 40px rgba(0,0,0,0.2);
  }
  
  .paper-content {
    font-family: "Songti SC", "SimSun", serif;
    line-height: 2;
    color: #333;
    font-size: 15px;
    
    .dark & {
      color: #d4d4d4;
    }
  }
}
</style>
