<template>
  <div class="app-container detail-page">
    <div class="page-header">
      <el-button link class="back-btn" @click="goBack">
        <el-icon><Back /></el-icon>返回房源列表
      </el-button>
      
      <div class="header-main">
        <div class="title-wrap">
          <h2 class="title">{{ detail.title || '房源详情' }}</h2>
          <div class="tags">
            <span class="status-dot" :class="getStatusDotClass(detail)"></span>
            <span class="status-text">{{ getStatusText(detail) }}</span>
            <span class="divider">|</span>
            <span class="text-tertiary">{{ detail.rentTypeLabel || '未知出租方式' }}</span>
          </div>
        </div>
        <div class="actions" v-if="detail.status === 0">
          <el-button type="primary" :loading="submitLoading" @click="handleAudit(1)">审核通过</el-button>
          <el-button @click="handleAudit(3)">审核拒绝</el-button>
        </div>
      </div>
      
      <div class="summary-bar">
        <div class="summary-item">
          <div class="lbl">月租金</div>
          <div class="val text-danger">¥{{ detail.monthlyRent || 0 }}</div>
        </div>
        <div class="summary-item">
          <div class="lbl">押金</div>
          <div class="val">¥{{ detail.deposit || 0 }}</div>
        </div>
        <div class="summary-item">
          <div class="lbl">发布时间</div>
          <div class="val">{{ formatDateTime(detail.createTime) || '-' }}</div>
        </div>
        <div class="summary-item">
          <div class="lbl">发布人</div>
          <div class="val">{{ detail.landlordName || '-' }} <span class="text-secondary ml-1">({{ detail.landlordPhone || '-' }})</span></div>
        </div>
      </div>
    </div>

    <div class="detail-content">
      <!-- 左侧：主信息区 -->
      <div class="main-panel">
        <div class="content-section">
          <div class="section-title">基础信息</div>
          <div class="info-grid">
            <div class="info-item">
              <span class="lbl">户型</span>
              <span class="val">{{ detail.roomNum || 0 }}室{{ detail.hallNum || 0 }}厅{{ detail.toiletNum || 0 }}卫</span>
            </div>
            <div class="info-item">
              <span class="lbl">面积</span>
              <span class="val">{{ detail.area || 0 }}㎡</span>
            </div>
            <div class="info-item">
              <span class="lbl">朝向</span>
              <span class="val">{{ detail.orientationLabel || '-' }}</span>
            </div>
            <div class="info-item">
              <span class="lbl">楼层</span>
              <span class="val">{{ detail.floor }}/{{ detail.totalFloor }}层</span>
            </div>
            <div class="info-item">
              <span class="lbl">装修</span>
              <span class="val">{{ detail.decorationLabel || '-' }}</span>
            </div>
            <div class="info-item">
              <span class="lbl">付款方式</span>
              <span class="val">{{ detail.payMethodLabel || '-' }}</span>
            </div>
            <div class="info-item full-width">
              <span class="lbl">详细地址</span>
              <span class="val">{{ detail.province }}{{ detail.city }}{{ detail.district }} {{ detail.address }}</span>
            </div>
          </div>
        </div>

        <div class="content-divider"></div>

        <div class="content-section">
          <div class="section-title">房源配置</div>
          <div class="facility-tags" v-if="detail.facilities?.length">
            <span class="facility-tag" v-for="item in detail.facilities" :key="item">{{ item }}</span>
          </div>
          <div class="text-tertiary" v-else>暂无配置信息</div>
        </div>

        <div class="content-divider"></div>

        <div class="content-section">
          <div class="section-title">房源描述</div>
          <div class="desc-text">{{ detail.description || '暂无描述' }}</div>
        </div>

        <div class="content-divider"></div>

        <div class="content-section">
          <div class="section-title">房源图片</div>
          <div class="image-grid" v-if="detail.images?.length">
            <el-image
              v-for="(img, idx) in detail.images"
              :key="idx"
              :src="img"
              :preview-src-list="detail.images"
              :initial-index="idx"
              fit="cover"
              class="house-image"
            />
          </div>
          <div class="text-tertiary" v-else>暂无图片</div>
        </div>
      </div>

      <!-- 右侧：状态与操作记录区 -->
      <div class="side-panel">
        <div class="side-section">
          <div class="section-title">审核与状态信息</div>
          
          <div class="status-alert error" v-if="detail.status === 3 && detail.auditRemark">
            <el-icon class="status-icon"><Warning /></el-icon>
            <div class="status-content">
              <div class="status-title">审核被拒</div>
              <div class="status-desc">{{ detail.auditRemark }}</div>
            </div>
          </div>
          
          <div class="status-alert info" v-if="detail.status === 3 && detail.offlineReason">
            <el-icon class="status-icon"><InfoFilled /></el-icon>
            <div class="status-content">
              <div class="status-title">已下架</div>
              <div class="status-desc">{{ detail.offlineReason }}</div>
            </div>
          </div>
          
          <div class="stat-info">
            <div class="stat-item">
              <span class="lbl">浏览量</span>
              <span class="val">{{ detail.viewCount || 0 }}</span>
            </div>
            <div class="stat-item">
              <span class="lbl">收藏数</span>
              <span class="val">{{ detail.collectCount || 0 }}</span>
            </div>
            <div class="stat-item">
              <span class="lbl">最近更新</span>
              <span class="val">{{ formatDateTime(detail.updateTime) || '-' }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Back, Warning, InfoFilled } from '@element-plus/icons-vue'
import { getHouseDetail, auditHouse } from '@/api/house'
import { formatDateTime, houseStatusMap } from '@/utils/format'
import { useAppStore } from '@/stores/app'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()

const loading = ref(false)
const submitLoading = ref(false)
const detail = ref({})

async function fetchDetail() {
  loading.value = true
  try {
    const res = await getHouseDetail(route.params.id)
    detail.value = res.data || {}
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

function getStatusDotClass(row) {
  const status = row.status
  if (status === 0) return 'dot-warning'
  if (status === 1) return 'dot-success'
  if (status === 2) return 'dot-primary'
  if (status === 3 && row.auditRemark) return 'dot-danger'
  return 'dot-disabled'
}

function getStatusText(row) {
  if (row.status === 3) {
    if (row.auditRemark) return '审核拒绝'
    if (row.offlineReason) return '已下架'
  }
  return houseStatusMap[row.status]?.text || '未知状态'
}

function goBack() {
  const currentView = { name: route.name, path: route.path }
  appStore.delVisitedView(currentView)
  appStore.delCachedView(currentView)
  router.push('/house/index')
}

async function handleAudit(status) {
  if (status === 1) {
    try {
      await ElMessageBox.confirm('确定通过该房源吗？', '提示', { type: 'warning' })
    } catch { return }
    submitLoading.value = true
    try {
      await auditHouse(detail.value.id, { status: 1 })
      ElMessage.success('审核通过')
      fetchDetail()
    } finally { submitLoading.value = false }
  } else {
    let value = ''
    try {
      const result = await ElMessageBox.prompt('请输入拒绝原因', '审核拒绝', {
        inputType: 'textarea',
        inputPlaceholder: '请输入拒绝原因',
        inputValidator: (val) => val && val.trim() ? true : '请输入拒绝原因'
      })
      value = result.value
    } catch { return }
    
    submitLoading.value = true
    try {
      await auditHouse(detail.value.id, { status: 3, auditRemark: value })
      ElMessage.success('已拒绝')
      fetchDetail()
    } finally { submitLoading.value = false }
  }
}

onMounted(() => fetchDetail())
</script>

<style lang="scss" scoped>
.detail-page {
  display: flex;
  flex-direction: column;
}

.page-header {
  padding-bottom: 24px;
}

.back-btn {
  font-size: 13px;
  color: var(--text-secondary);
  margin-bottom: 16px;
  padding: 0;
  &:hover { color: var(--text-primary); }
}

.header-main {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 24px;

  .title-wrap {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .title {
    font-size: 24px;
    font-weight: 700;
    color: var(--text-primary);
    margin: 0;
  }

  .tags {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 13px;
  }
}

.summary-bar {
  display: flex;
  gap: 48px;
  border-top: 1px solid var(--border-subtle);
  padding-top: 20px;

  .summary-item {
    display: flex;
    flex-direction: column;
    gap: 4px;

    .lbl {
      font-size: 12px;
      color: var(--text-secondary);
    }
    .val {
      font-size: 16px;
      font-weight: 600;
      color: var(--text-primary);
    }
    .text-danger {
      color: var(--accent-danger);
    }
  }
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  &.dot-warning { background-color: var(--accent-warning); box-shadow: 0 0 0 2px rgba(245, 158, 11, 0.2); }
  &.dot-success { background-color: var(--accent-success); box-shadow: 0 0 0 2px rgba(22, 163, 74, 0.2); }
  &.dot-primary { background-color: var(--accent-primary); }
  &.dot-disabled { background-color: var(--text-tertiary); }
}
.status-text {
  font-weight: 500;
  color: var(--text-primary);
}
.divider { color: var(--border-strong); }
.text-tertiary { color: var(--text-tertiary); }
.text-secondary { color: var(--text-secondary); }

.detail-content {
  display: flex;
  gap: 32px;
  align-items: flex-start;
  margin-top: 8px;

  @media (max-width: 1024px) {
    flex-direction: column;
  }
}

.main-panel {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.content-section {
  padding: 24px 0;
}

.content-divider {
  height: 1px;
  background-color: var(--border-subtle);
  margin: 0;
}

.side-panel {
  width: 320px;
  flex-shrink: 0;

  @media (max-width: 1024px) {
    width: 100%;
  }
}

.side-section {
  background-color: var(--bg-panel);
  border: 1px solid var(--border-subtle);
  border-radius: var(--radius-card);
  padding: 24px;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: 20px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px 24px;

  .info-item {
    display: flex;
    flex-direction: column;
    gap: 6px;

    &.full-width {
      grid-column: 1 / -1;
    }

    .lbl {
      font-size: 13px;
      color: var(--text-secondary);
    }
    .val {
      font-size: 15px;
      color: var(--text-primary);
      line-height: 1.5;
    }
  }
}

.facility-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;

  .facility-tag {
    font-size: 13px;
    padding: 6px 12px;
    background-color: var(--bg-base);
    color: var(--text-primary);
    border: 1px solid var(--border-subtle);
    border-radius: var(--radius-input);
  }
}

.desc-text {
  font-size: 15px;
  line-height: 1.6;
  color: var(--text-primary);
  white-space: pre-wrap;
}

.image-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 16px;

  .house-image {
    width: 100%;
    aspect-ratio: 4 / 3;
    border-radius: var(--radius-tag);
    border: 1px solid var(--border-subtle);
    cursor: pointer;
    transition: opacity var(--anim-hover);

    &:hover { opacity: 0.85; }
  }
}

.status-alert {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  border-radius: var(--radius-card);
  margin-bottom: 24px;
  
  &.error {
    background-color: rgba(220, 38, 38, 0.05);
    border: 1px solid rgba(220, 38, 38, 0.2);
    color: var(--accent-danger);
  }
  
  &.info {
    background-color: var(--bg-panel);
    border: 1px solid var(--border-subtle);
    color: var(--text-secondary);
  }

  .status-icon {
    font-size: 16px;
    margin-top: 2px;
  }

  .status-content {
    display: flex;
    flex-direction: column;
    gap: 4px;

    .status-title {
      font-size: 14px;
      font-weight: 600;
    }
    .status-desc {
      font-size: 13px;
      line-height: 1.5;
      color: inherit;
      opacity: 0.9;
    }
  }
}

.stat-info {
  display: flex;
  flex-direction: column;
  gap: 16px;

  .stat-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding-bottom: 12px;
    border-bottom: 1px solid var(--border-subtle);
    
    &:last-child {
      border-bottom: none;
      padding-bottom: 0;
    }

    .lbl {
      font-size: 13px;
      color: var(--text-secondary);
    }
    .val {
      font-size: 14px;
      font-weight: 500;
      color: var(--text-primary);
    }
  }
}
</style>
