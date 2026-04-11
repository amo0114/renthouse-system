<template>
  <div class="app-container dashboard-page">
    <div class="page-header">
      <div class="page-header__content">
        <h1 class="page-header__title">工作台</h1>
        <p class="page-header__description">优先处理风险项与待办任务，掌控全局经营动态。</p>
      </div>
      <div class="page-header__actions">
        <el-button @click="router.push('/house/index')">查看房源</el-button>
        <el-button type="primary" @click="router.push('/agreement/index')">查看合同</el-button>
      </div>
    </div>

    <!-- 第一层：今日优先处理 -->
    <div class="section-title">今日优先处理</div>
    <div class="priority-grid">
      <el-card
        v-for="item in priorityCards"
        :key="item.title"
        class="priority-card cursor-pointer"
        @click="item.action"
      >
        <div class="priority-card__header">
          <div class="priority-card__title">
            <span class="status-dot" :class="`status-dot--${item.risk}`"></span>
            {{ item.title }}
          </div>
          <el-icon class="priority-card__icon"><ArrowRight /></el-icon>
        </div>
        <div class="priority-card__content">
          <div class="priority-card__value">{{ item.value }}</div>
          <div class="priority-card__desc">{{ item.desc }}</div>
        </div>
      </el-card>
    </div>

    <!-- 第二层：经营总览 -->
    <div class="section-title mt-20">经营总览</div>
    <div class="overview-grid">
      <el-card class="overview-card">
        <div class="overview-card__header">活跃合同</div>
        <div class="overview-card__value">{{ statistics.activeAgreements || 0 }}</div>
        <div class="overview-card__trend positive">
          <el-icon><TopRight /></el-icon> 较上月 +12%
        </div>
      </el-card>
      <el-card class="overview-card">
        <div class="overview-card__header">本月回款</div>
        <div class="overview-card__value">¥{{ ((statistics.monthlyIncome || 0) / 100).toLocaleString() }}</div>
        <div class="overview-card__trend positive">
          <el-icon><TopRight /></el-icon> 较上月 +5.2%
        </div>
      </el-card>
      <el-card class="overview-card">
        <div class="overview-card__header">可租房源</div>
        <div class="overview-card__value">{{ statistics.houseStatus?.published || 0 }}</div>
        <div class="overview-card__trend negative">
          <el-icon><BottomRight /></el-icon> 较上月 -2%
        </div>
      </el-card>
      <el-card class="overview-card">
        <div class="overview-card__header">整体出租率</div>
        <div class="overview-card__value">{{ calculateOccupancyRate() }}%</div>
        <div class="overview-card__trend positive">
          <el-icon><TopRight /></el-icon> 较上月 +1.5%
        </div>
      </el-card>
    </div>

    <!-- 第三层：趋势与异常 -->
    <div class="section-title mt-20">趋势与异常</div>
    <div class="trend-grid">
      <el-card class="trend-card">
        <div class="card-header">
          <span class="card-title">经营趋势</span>
          <el-radio-group v-model="trendType" size="small" @change="fetchTrendData">
            <el-radio-button label="week">7天</el-radio-button>
            <el-radio-button label="month">30天</el-radio-button>
          </el-radio-group>
        </div>
        <div ref="trendChartRef" class="chart-panel"></div>
      </el-card>

      <el-card class="trend-card">
        <div class="card-header">
          <span class="card-title">房源状态结构</span>
        </div>
        <div ref="pieChartRef" class="chart-panel"></div>
      </el-card>
    </div>

  </div>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted, watch, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ArrowRight, TopRight, BottomRight } from '@element-plus/icons-vue'
import { getStatistics, getTrendData, getTodoList } from '@/api/dashboard'
import { getPendingHouseList } from '@/api/house'
import { getRepairPage } from '@/api/repair'
import { useAppStore } from '@/stores/app'

const router = useRouter()
const appStore = useAppStore()

const statistics = ref({
  totalUsers: 0,
  totalHouses: 0,
  activeAgreements: 0,
  monthlyIncome: 0,
  houseStatus: {}
})

const pendingHousesCount = ref(0)
const pendingRepairsCount = ref(0)

const trendType = ref('week')
const trendChartRef = ref()
let trendChart = null

const pieChartRef = ref()
let pieChart = null

function getCssVar(varName) {
  return getComputedStyle(document.documentElement).getPropertyValue(varName).trim()
}

watch(() => appStore.isDark, () => {
  nextTick(() => {
    initTrendChart()
    initPieChart()
    fetchTrendData()
    fetchStatistics()
  })
})

const priorityCards = computed(() => {
  const cards = [
    {
      title: '待审核房源',
      value: pendingHousesCount.value,
      desc: '需尽快确认上架',
      risk: pendingHousesCount.value > 5 ? 'high' : 'medium',
      action: () => router.push('/house/audit')
    },
    {
      title: '待处理报修',
      value: pendingRepairsCount.value,
      desc: '租客提交的维修工单',
      risk: pendingRepairsCount.value > 3 ? 'high' : 'medium',
      action: () => router.push('/repair')
    }
  ]
  return cards
})

function calculateOccupancyRate() {
  const total = statistics.value.totalHouses || 1 // prevent div by 0
  const rented = statistics.value.houseStatus?.rented || 0
  return total > 0 ? Math.round((rented / total) * 100) : 0
}

function initTrendChart() {
  if (!trendChartRef.value) return
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendChartRef.value)
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { top: 30, left: 10, right: 10, bottom: 10, containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: [], axisLine: { lineStyle: { color: getCssVar('--border-strong') } } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: getCssVar('--border-subtle') } } },
    series: [
      { name: '新增用户', type: 'line', smooth: true, showSymbol: false, itemStyle: { color: getCssVar('--accent-primary') }, data: [] },
      { name: '新增房源', type: 'line', smooth: true, showSymbol: false, itemStyle: { color: getCssVar('--accent-success') }, data: [] },
      { name: '新签合同', type: 'line', smooth: true, showSymbol: false, itemStyle: { color: getCssVar('--accent-warning') }, data: [] }
    ]
  })
}

function initPieChart() {
  if (!pieChartRef.value) return
  if (pieChart) pieChart.dispose()
  pieChart = echarts.init(pieChartRef.value)
  pieChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: '0%', left: 'center', itemWidth: 8, itemHeight: 8, icon: 'circle', textStyle: { color: getCssVar('--text-secondary') } },
    series: [
      {
        name: '房源状态',
        type: 'pie',
        radius: ['50%', '70%'],
        center: ['50%', '45%'],
        avoidLabelOverlap: false,
        itemStyle: { borderColor: getCssVar('--bg-panel'), borderWidth: 2 },
        label: { show: false },
        data: []
      }
    ]
  })
}

async function fetchStatistics() {
  try {
    const res = await getStatistics()
    statistics.value = { ...statistics.value, ...(res.data || {}) }
    if (pieChart && statistics.value.houseStatus) {
      const s = statistics.value.houseStatus
      const hasData = s.published > 0 || s.pending > 0 || s.rented > 0 || s.offline > 0
      
      if (hasData) {
        pieChart.setOption({
          series: [{
            data: [
              { value: s.published || 0, name: '已发布', itemStyle: { color: getCssVar('--accent-success') } },
              { value: s.pending || 0, name: '审核中', itemStyle: { color: getCssVar('--accent-warning') } },
              { value: s.rented || 0, name: '已租出', itemStyle: { color: getCssVar('--accent-primary') } },
              { value: s.offline || 0, name: '已下架', itemStyle: { color: getCssVar('--text-tertiary') } }
            ].filter(item => item.value > 0)
          }]
        })
      } else {
        pieChart.setOption({
          series: [{
            data: [
              { value: 1, name: '暂无数据', itemStyle: { color: getCssVar('--border-subtle') } }
            ]
          }]
        })
      }
    }
  } catch (error) {
    console.error('获取统计失败:', error)
  }
}

async function fetchTrendData() {
  try {
    const res = await getTrendData({ type: trendType.value })
    const data = res.data || {}
    trendChart?.setOption({
      xAxis: { data: data.dates || [] },
      series: [
        { data: data.users || [] },
        { data: data.houses || [] },
        { data: data.agreements || [] }
      ]
    })
  } catch (error) {
    console.error('获取趋势失败:', error)
  }
}

async function fetchPendingTasks() {
  try {
    const resHouse = await getPendingHouseList({ pageNo: 1, pageSize: 1 })
    pendingHousesCount.value = resHouse.data?.total || 0
    const resRepair = await getRepairPage({ status: 0, pageNo: 1, pageSize: 1 })
    pendingRepairsCount.value = resRepair.data?.total || 0
  } catch (error) {
    console.error('获取待办失败:', error)
  }
}

function handleResize() {
  trendChart?.resize()
  pieChart?.resize()
}

onMounted(() => {
  initTrendChart()
  initPieChart()
  fetchStatistics()
  fetchTrendData()
  fetchPendingTasks()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  pieChart?.dispose()
})
</script>

<style lang="scss" scoped>
.dashboard-page {
  display: flex;
  flex-direction: column;
  gap: var(--module-spacing);
}

.priority-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--module-spacing);
  @media (max-width: 1200px) { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  @media (max-width: 768px) { grid-template-columns: 1fr; }

  .priority-card {
    cursor: pointer;
    background-color: var(--bg-panel);
    border: 1px solid var(--border-subtle);
    border-radius: var(--radius-card);
    transition: border-color var(--anim-hover);

    &:hover {
      border-color: var(--border-strong);
      .priority-card__icon { color: var(--text-primary); transform: translateX(2px); }
    }

    :deep(.el-card__body) { padding: 16px; }

    &__header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 12px;
    }

    &__title {
      font-size: 13px;
      font-weight: 500;
      color: var(--text-secondary);
      display: flex;
      align-items: center;
      gap: 8px;
    }

    &__icon {
      color: var(--text-tertiary);
      transition: all var(--anim-hover);
    }

    &__content {
      display: flex;
      flex-direction: column;
      gap: 4px;
    }

    &__value {
      font-size: 28px;
      font-weight: 600;
      color: var(--text-primary);
      line-height: 1;
    }

    &__desc {
      font-size: 12px;
      color: var(--text-tertiary);
    }
  }
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  &--high { background-color: var(--accent-danger); box-shadow: 0 0 0 2px rgba(220, 38, 38, 0.2); }
  &--medium { background-color: var(--accent-warning); box-shadow: 0 0 0 2px rgba(245, 158, 11, 0.2); }
  &--low { background-color: var(--accent-success); }
}

.overview-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--module-spacing);
  @media (max-width: 1200px) { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  @media (max-width: 768px) { grid-template-columns: 1fr; }

  .overview-card {
    :deep(.el-card__body) { padding: 20px; }

    &__header {
      font-size: 13px;
      color: var(--text-secondary);
      margin-bottom: 8px;
    }

    &__value {
      font-size: 24px;
      font-weight: 600;
      color: var(--text-primary);
      margin-bottom: 8px;
    }

    &__trend {
      font-size: 12px;
      display: flex;
      align-items: center;
      gap: 4px;
      &.positive { color: var(--accent-success); }
      &.negative { color: var(--text-secondary); }
    }
  }
}

.trend-grid {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: var(--module-spacing);
  @media (max-width: 1024px) { grid-template-columns: 1fr; }

  .trend-card {
    :deep(.el-card__body) { padding: 20px; }
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 20px;

    .card-title {
      font-size: 14px;
      font-weight: 600;
      color: var(--text-primary);
    }
  }

  .chart-panel {
    height: 280px;
    width: 100%;
  }
}

.cursor-pointer {
  cursor: pointer;
}
</style>
