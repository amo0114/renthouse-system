<template>
  <div class="app-container detail-page-apple">
    <!-- 极简粘性工具栏 -->
    <div class="page-topbar">
      <div class="topbar-left">
        <el-button link class="back-btn" @click="goBack">
          <el-icon><ArrowLeft /></el-icon>返回
        </el-button>
      </div>
      <div class="topbar-center">
        <span class="status-dot" :class="getStatusClass(detail.status)"></span>
        <span class="status-text">{{ getStatusText(detail) }}</span>
        <span class="divider"></span>
        <span class="meta-text">ID {{ detail.id }}</span>
        <span class="divider"></span>
        <span class="meta-text">更新于 {{ formatDateTime(detail.updateTime || detail.createTime) }}</span>
      </div>
      <div class="topbar-right">
        <template v-if="detail.status === 0">
          <el-button
            type="success"
            size="small"
            :loading="submitLoading"
            @click="handleAudit(1)"
          >
            审核通过
          </el-button>
          <el-button
            type="danger"
            size="small"
            :loading="submitLoading"
            @click="handleAudit(3)"
          >
            审核拒绝
          </el-button>
        </template>
      </div>
    </div>

    <!-- 首屏双栏 45 / 55 -->
    <div class="hero-section">
      <!-- 左侧：图片区 (45%) -->
      <div class="hero-gallery">
        <div class="main-image-wrapper">
          <el-image 
            v-if="currentImage" 
            :src="currentImage" 
            :preview-src-list="detail.images && detail.images.length ? detail.images : [currentImage]"
            class="main-image" 
            fit="cover" />
          <div class="main-image empty-image" v-else>
            暂无图片
          </div>
        </div>
        
        <div class="thumbnail-list" v-if="detail.images && detail.images.length > 1">
          <div 
            v-for="(img, idx) in displayThumbnails" 
            :key="idx" 
            class="thumbnail-wrapper"
            :class="{ active: currentImage === img }"
            @click="currentImage = img"
          >
            <el-image :src="img" class="thumbnail" fit="cover" />
            <div class="more-overlay" v-if="idx === 3 && detail.images.length > 5">
              +{{ detail.images.length - 4 }}
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧：标题与决策信息 (55%) -->
      <div class="hero-info">
        <div class="info-meta">
          <span class="status-dot" :class="getStatusClass(detail.status)"></span>
          <span class="status-text">{{ getStatusText(detail) }}</span>
          <span class="divider"></span>
          <span>{{ detail.rentTypeLabel || '未知出租方式' }}</span>
          <span class="divider"></span>
          <span>ID {{ detail.id }}</span>
        </div>
        
        <h1 class="info-title">{{ detail.title || '暂无标题' }}</h1>
        <div class="info-address">{{ detail.province }}{{ detail.city }}{{ detail.district }} {{ detail.address }}</div>
        
        <div class="info-price">
          <span class="currency">¥</span>
          <span class="amount">{{ detail.monthlyRent || 0 }}</span>
          <span class="period">/月</span>
        </div>

        <div class="info-metrics">
          <div class="metric">
            <span class="val">{{ detail.roomTypeStr || (detail.roomNum !== undefined ? `${detail.roomNum}室${detail.hallNum}厅` : '-') }}</span>
            <span class="lbl">户型</span>
          </div>
          <div class="metric">
            <span class="val">{{ detail.area || 0 }} ㎡</span>
            <span class="lbl">面积</span>
          </div>
          <div class="metric">
            <span class="val">{{ detail.floorStr || (detail.floor !== undefined ? `${detail.floor}/${detail.totalFloor}层` : '-') }}</span>
            <span class="lbl">楼层</span>
          </div>
          <div class="metric">
            <span class="val">{{ detail.decorationLabel || '-' }}</span>
            <span class="lbl">装修</span>
          </div>
        </div>

        <!-- 审核动作 / 风险信息 紧靠首屏右下 -->
        <div class="info-actions">
          <div class="action-buttons" v-if="detail.status === 0">
            <el-button type="primary" class="btn-primary" :loading="submitLoading" @click="handleAudit(1)">审核通过</el-button>
            <el-button class="btn-default" @click="handleAudit(3)">审核拒绝</el-button>
          </div>
          
          <div class="risk-info" v-if="detail.status === 3 && (detail.auditRemark || detail.offlineReason)">
            <span class="risk-label">{{ detail.auditRemark ? '拒绝原因' : '下架原因' }}</span>
            <span class="risk-text">{{ detail.auditRemark || detail.offlineReason }}</span>
          </div>
        </div>
      </div>
    </div>

    <div class="content-divider"></div>

    <!-- 首屏以下：5 个内容块 -->
    <div class="content-sections">
      
      <section class="section-block">
        <h3 class="section-title">房源概览</h3>
        <div class="data-grid">
          <div class="data-item">
            <span class="lbl">房屋类型</span><span class="val">{{ detail.houseTypeLabel || '-' }}</span>
          </div>
          <div class="data-item">
            <span class="lbl">建造年份</span><span class="val">{{ detail.buildYear ? detail.buildYear + '年' : '-' }}</span>
          </div>
          <div class="data-item">
            <span class="lbl">朝向</span><span class="val">{{ detail.orientationLabel || '-' }}</span>
          </div>
          <div class="data-item">
            <span class="lbl">系统关注度</span><span class="val">{{ heatLevelText }}</span>
          </div>
        </div>
      </section>

      <section class="section-block">
        <h3 class="section-title">租赁与位置</h3>
        <div class="data-grid">
          <div class="data-item">
            <span class="lbl">付款方式</span><span class="val">{{ detail.payMethodLabel || '-' }}</span>
          </div>
          <div class="data-item">
            <span class="lbl">押金</span><span class="val">¥{{ detail.deposit || 0 }}</span>
          </div>
          <div class="data-item">
            <span class="lbl">最短租期</span><span class="val">{{ detail.minLease ? detail.minLease + '个月' : '-' }}</span>
          </div>
          <div class="data-item">
            <span class="lbl">可入住时间</span><span class="val">{{ detail.checkInTime || '-' }}</span>
          </div>
          <div class="data-item full-width">
            <span class="lbl">地铁周边</span><span class="val">{{ detail.subwayStation ? `${detail.subwayStation} (${detail.subwayDistance}米)` : '-' }}</span>
          </div>
        </div>
      </section>

      <section class="section-block">
        <h3 class="section-title">配置与设施</h3>
        <div class="facility-grid" v-if="filteredFacilities.length">
          <div class="facility-item" v-for="item in filteredFacilities" :key="item.name">
            <span class="facility-icon" v-html="item.svg"></span>
            <span class="facility-name">{{ item.name }}</span>
          </div>
        </div>
        <div class="empty-text" v-else>暂无配置设施</div>
      </section>

      <section class="section-block">
        <h3 class="section-title">房源描述</h3>
        <div class="description-text">
          {{ detail.description || '暂无描述' }}
        </div>
      </section>

      <section class="section-block">
        <h3 class="section-title">发布人与操作记录</h3>
        
        <div class="publisher-info">
          <span class="lbl">发布责任人</span>
          <div class="pub-details">
            <span class="pub-name">{{ detail.landlord?.name || detail.landlordName || '未知房东' }}</span>
            <span class="pub-contact">{{ detail.landlord?.mobile || detail.landlordPhone || '-' }}</span>
          </div>
        </div>

        <div class="operation-log">
          <span class="lbl">操作记录</span>
          <div class="log-list">
            <div class="log-item">
              <span class="log-time">{{ formatDateTime(detail.createTime) }}</span>
              <span class="log-event">创建房源并提交审核</span>
            </div>
            <div class="log-item" v-if="detail.status !== 0">
              <span class="log-time">{{ formatDateTime(detail.updateTime || detail.createTime) }}</span>
              <span class="log-event">状态变更为 {{ getStatusText(detail) }}</span>
            </div>
          </div>
        </div>
      </section>

    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { getHouseDetail, auditHouse } from '@/api/house'
import { formatDateTime, houseStatusMap } from '@/utils/format'
import { useAppStore } from '@/stores/app'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()

const loading = ref(false)
const submitLoading = ref(false)
const detail = ref({})
const currentImage = ref('')

async function fetchDetail() {
  loading.value = true
  try {
    const res = await getHouseDetail(route.params.id)
    detail.value = res.data || {}
    if (detail.value.coverUrl) {
      currentImage.value = detail.value.coverUrl
    } else if (detail.value.images && detail.value.images.length > 0) {
      currentImage.value = detail.value.images[0]
    }
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

const displayThumbnails = computed(() => {
  if (!detail.value.images) return []
  return detail.value.images.slice(0, 5)
})

const heatLevelText = computed(() => {
  const views = detail.value.viewCount || 0
  const collects = detail.value.collectCount || 0
  const score = views + collects * 5
  if (score > 200) return '高'
  if (score > 50) return '普通'
  return '低'
})

// 矢量图标映射
const svgIcons = {
  '空调': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="3" y="6" width="18" height="12" rx="2"/><path d="M7 14h10"/><path d="M7 10h10"/><path d="M12 10v4"/></svg>',
  '冰箱': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="5" y="3" width="14" height="18" rx="2"/><path d="M5 10h14"/><path d="M9 6v2"/><path d="M9 14v4"/></svg>',
  '洗衣机': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="4" y="3" width="16" height="18" rx="2"/><circle cx="12" cy="13" r="5"/><path d="M8 6h3"/></svg>',
  '热水器': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="5" y="3" width="14" height="18" rx="4"/><path d="M12 8v4"/><circle cx="12" cy="16" r="2"/></svg>',
  '宽带': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M5 12.55a11 11 0 0 1 14.08 0"/><path d="M1.42 9a16 16 0 0 1 21.16 0"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0"/><line x1="12" y1="20" x2="12.01" y2="20"/></svg>',
  '电视': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="2" y="7" width="20" height="13" rx="2"/><path d="M8 3l4 4 4-4"/></svg>',
  '衣柜': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="4" y="3" width="16" height="18" rx="1"/><path d="M12 3v18"/><path d="M10 12v2"/><path d="M14 12v2"/></svg>',
  '床': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M3 11v8"/><path d="M21 11v8"/><path d="M3 15h18"/><path d="M6 11v-3a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v3"/></svg>',
  '燃气': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M12 21a6 6 0 0 0 6-6c0-3-3-5-6-11-3 6-6 8-6 11a6 6 0 0 0 6 6z"/><path d="M12 21a2.5 2.5 0 0 0 2.5-2.5c0-1.5-2.5-3.5-2.5-3.5s-2.5 2-2.5 3.5A2.5 2.5 0 0 0 12 21z"/></svg>',
  '桌椅': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M5 8h14"/><path d="M7 8v10"/><path d="M17 8v10"/><path d="M3 14h2"/><path d="M19 14h2"/><path d="M7 11h10"/></svg>',
  '暖气': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="M7 5v14"/><path d="M11 5v14"/><path d="M15 5v14"/></svg>',
  '电梯': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="5" y="3" width="14" height="18" rx="2"/><path d="M12 7l3 3m-3-3l-3 3m3-3v6"/><path d="M12 17l-3-3m3 3l3-3m-3 3v-6"/></svg>',
  '阳台': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M3 13h18v8H3z"/><path d="M3 13V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v8"/><path d="M7 13v8"/><path d="M17 13v8"/></svg>',
  '智能门锁': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="7" y="11" width="10" height="10" rx="2"/><path d="M12 11V7a3 3 0 0 0-6 0v4"/></svg>',
  '沙发': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M4 11v6a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-6"/><path d="M4 11V7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v4"/><path d="M12 5v14"/></svg>',
  '独立卫生间': '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M9 6a3 3 0 1 1 6 0v2H9V6z"/><path d="M5 8h14v10a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V8z"/><path d="M12 14v2"/></svg>'
}

const filteredFacilities = computed(() => {
  const all = detail.value.facilities || []
  
  return all.map(name => ({
    name,
    svg: svgIcons[name] || '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path stroke-linecap="round" stroke-linejoin="round" d="M9 12.75L11.25 15 15 9.75M21 12a9 9 0 11-18 0 9 9 0 0118 0z" /></svg>'
  }))
})

function getStatusClass(status) {
  if (status === 0) return 'status-pending'
  if (status === 1) return 'status-published'
  if (status === 2) return 'status-rented'
  if (status === 3) return 'status-offline'
  return 'status-default'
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
/* 
  Apple 式简约高级 (Minimalist & Typographic)
  兼容深色模式：全面使用 SCSS 变量
  布局收紧：最大宽度缩小，间距更紧凑
*/

.detail-page-apple {
  background-color: var(--bg-panel);
  min-height: 100vh;
  padding: 0 0 60px 0;
  color: var(--text-primary);
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
}

/* 顶部极简粘性工具栏 */
.page-topbar {
  position: sticky;
  top: 0;
  z-index: 100;
  background: var(--bg-panel);
  padding: 10px 32px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid var(--border-subtle);
  font-size: 13px;
  
  .topbar-left, .topbar-right {
    width: 200px;
  }
  
  .back-btn {
    font-size: 14px;
    color: var(--text-primary);
    font-weight: 400;
    &:hover { opacity: 0.7; }
  }

  .topbar-center {
    flex: 1;
    display: flex;
    justify-content: center;
    align-items: center;
    gap: 8px;
    color: var(--text-secondary);
    
    .status-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      &.status-pending { background: var(--accent-warning); }
      &.status-published { background: var(--accent-success); }
      &.status-rented { background: var(--accent-primary); }
      &.status-offline { background: var(--accent-danger); }
      &.status-default { background: var(--text-tertiary); }
    }
    
    .status-text { color: var(--text-primary); }
    .divider { width: 3px; height: 3px; background: var(--border-strong); border-radius: 50%; }
    .meta-text { color: var(--text-secondary); }
  }
}

/* 首屏双栏 45 / 55 */
.hero-section {
  display: flex;
  gap: 32px;
  padding: 24px 32px;
  max-width: 1024px;
  margin: 0 auto;
  align-items: flex-start;

  @media (max-width: 900px) {
    flex-direction: column;
  }
}

/* 左侧图片区 (45%) */
.hero-gallery {
  flex: 0 0 45%;
  min-width: 0;

  .main-image-wrapper {
    width: 100%;
    aspect-ratio: 4 / 3;
    max-height: 320px;
    border-radius: 8px;
    overflow: hidden;
    background: var(--surface-muted);
    margin-bottom: 10px;
    
    .main-image {
      width: 100%;
      height: 100%;
      cursor: zoom-in;
    }
    
    .empty-image {
      display: flex;
      justify-content: center;
      align-items: center;
      color: var(--text-tertiary);
      font-size: 13px;
    }
  }

  .thumbnail-list {
    display: flex;
    gap: 8px;
    
    .thumbnail-wrapper {
      position: relative;
      width: calc(20% - 6.4px);
      aspect-ratio: 4 / 3;
      border-radius: 4px;
      overflow: hidden;
      cursor: pointer;
      opacity: 0.5;
      transition: opacity 0.2s;
      
      &:hover, &.active { opacity: 1; }

      .thumbnail {
        width: 100%;
        height: 100%;
      }
      
      .more-overlay {
        position: absolute;
        inset: 0;
        background: rgba(0,0,0,0.5);
        color: #fff;
        display: flex;
        justify-content: center;
        align-items: center;
        font-size: 12px;
        font-weight: 500;
      }
    }
  }
}

/* 右侧：标题与决策信息 (55%) */
.hero-info {
  flex: 1;
  display: flex;
  flex-direction: column;

  .info-meta {
    font-size: 13px;
    color: var(--text-secondary);
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 10px;

    .status-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      &.status-pending { background: var(--accent-warning); }
      &.status-published { background: var(--accent-success); }
      &.status-rented { background: var(--accent-primary); }
      &.status-offline { background: var(--accent-danger); }
      &.status-default { background: var(--text-tertiary); }
    }
    .status-text { color: var(--text-primary); }
    .divider { width: 3px; height: 3px; background: var(--border-strong); border-radius: 50%; }
  }

  .info-title {
    font-size: 24px;
    font-weight: 600;
    color: var(--text-primary);
    line-height: 1.3;
    margin: 0 0 8px 0;
    letter-spacing: -0.01em;
  }

  .info-address {
    font-size: 14px;
    color: var(--text-secondary);
    margin-bottom: 20px;
  }

  .info-price {
    margin-bottom: 24px;
    color: var(--text-primary);
    
    .currency { font-size: 16px; font-weight: 500; }
    .amount { font-size: 28px; font-weight: 600; letter-spacing: -0.01em; margin: 0 2px; }
    .period { font-size: 13px; color: var(--text-secondary); }
  }

  .info-metrics {
    display: flex;
    gap: 32px;
    margin-bottom: 32px;

    .metric {
      display: flex;
      flex-direction: column;
      gap: 4px;
      
      .val { font-size: 16px; font-weight: 500; color: var(--text-primary); }
      .lbl { font-size: 12px; color: var(--text-secondary); }
    }
  }

  .info-actions {
    margin-top: auto;
    
    .action-buttons {
      display: flex;
      gap: 12px;

      .btn-primary {
        background-color: var(--accent-primary);
        border-color: var(--accent-primary);
        color: #fff;
        border-radius: 6px;
        font-weight: 500;
        padding: 8px 20px;
        height: auto;
        &:hover { opacity: 0.9; }
      }
      .btn-default {
        border-radius: 6px;
        border: 1px solid var(--border-strong);
        background: transparent;
        color: var(--text-primary);
        padding: 8px 20px;
        height: auto;
        &:hover { background-color: var(--surface-muted); }
      }
    }

    .risk-info {
      margin-top: 12px;
      font-size: 13px;
      
      .risk-label { color: var(--accent-danger); font-weight: 500; margin-right: 8px; }
      .risk-text { color: var(--text-primary); }
    }
  }
}

.content-divider {
  height: 1px;
  background-color: var(--border-subtle);
  max-width: 1024px;
  margin: 0 auto;
}

/* 首屏以下内容块 */
.content-sections {
  max-width: 1024px;
  margin: 0 auto;
  padding: 32px 32px;
  display: flex;
  flex-direction: column;
  gap: 40px;
}

.section-block {
  .section-title {
    font-size: 18px;
    font-weight: 600;
    color: var(--text-primary);
    margin: 0 0 16px 0;
    letter-spacing: -0.01em;
  }
}

/* 键值对网格 */
.data-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px 32px;
  
  @media (max-width: 768px) {
    grid-template-columns: repeat(2, 1fr);
  }

  .data-item {
    display: flex;
    flex-direction: column;
    gap: 4px;

    &.full-width { grid-column: 1 / -1; }
    
    .lbl { color: var(--text-secondary); font-size: 13px; }
    .val { color: var(--text-primary); font-size: 14px; }
  }
}

/* 矢量设施网格 */
.facility-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 20px 16px;

  @media (max-width: 900px) { grid-template-columns: repeat(4, 1fr); }
  @media (max-width: 600px) { grid-template-columns: repeat(3, 1fr); }

  .facility-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    
    .facility-icon {
      width: 22px;
      height: 22px;
      color: var(--text-secondary);
    }
    
    .facility-name {
      font-size: 13px;
      color: var(--text-primary);
    }
  }
}

.empty-text {
  color: var(--text-tertiary);
  font-size: 13px;
}

/* 描述文本 */
.description-text {
  font-size: 14px;
  line-height: 1.6;
  color: var(--text-primary);
  white-space: pre-wrap;
  max-width: 800px;
}

/* 发布人与记录 */
.publisher-info, .operation-log {
  display: flex;
  margin-bottom: 20px;
  max-width: 800px;
  
  .lbl {
    width: 100px;
    color: var(--text-secondary);
    font-size: 13px;
    flex-shrink: 0;
  }
}

.pub-details {
  display: flex;
  flex-direction: column;
  gap: 4px;
  
  .pub-name { color: var(--text-primary); font-size: 14px; font-weight: 500; }
  .pub-contact { color: var(--text-secondary); font-size: 13px; }
}

.log-list {
  display: flex;
  flex-direction: column;
  gap: 10px;

  .log-item {
    display: flex;
    align-items: baseline;
    font-size: 13px;
    
    .log-time {
      width: 140px;
      color: var(--text-secondary);
      font-family: ui-monospace, monospace;
    }
    .log-event {
      color: var(--text-primary);
    }
  }
}
</style>