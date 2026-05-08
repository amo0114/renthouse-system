<template>
  <div class="income-page">
    <van-nav-bar title="收入统计" left-arrow fixed placeholder @click-left="$router.back()" />

    <!-- 概览卡片 -->
    <div class="overview-card">
      <div class="overview-item">
        <span class="label">累计收入</span>
        <span class="amount primary">¥{{ formatAmount(overview.totalIncome) }}</span>
      </div>
      <div class="overview-row">
        <div class="overview-item small">
          <span class="label">本月收入</span>
          <span class="amount">¥{{ formatAmount(overview.monthIncome) }}</span>
          <span class="count">{{ overview.monthOrderCount || 0 }}笔</span>
        </div>
        <div class="overview-item small">
          <span class="label">待收款</span>
          <span class="amount warning">¥{{ formatAmount(overview.pendingAmount) }}</span>
          <span class="count">{{ overview.pendingCount || 0 }}笔</span>
        </div>
      </div>
      <div class="overview-row">
        <div class="overview-item small">
          <span class="label">今日收入</span>
          <span class="amount">¥{{ formatAmount(overview.todayIncome) }}</span>
        </div>
        <div class="overview-item small">
          <span class="label">昨日收入</span>
          <span class="amount">¥{{ formatAmount(overview.yesterdayIncome) }}</span>
        </div>
      </div>
    </div>

    <!-- 趋势图 -->
    <div class="trend-card">
      <div class="card-header">
        <span class="title">收入趋势</span>
        <div class="tabs">
          <span :class="{ active: trendDays === 7 }" @click="changeTrendDays(7)">近7天</span>
          <span :class="{ active: trendDays === 30 }" @click="changeTrendDays(30)">近30天</span>
        </div>
      </div>
      <!-- 懒加载图表：仅在可见时加载，优化首访性能 -->
      <LazyIncomeChart v-if="chartVisible" :data="trendData" />
      <div v-else-if="chartError" class="chart-error">
        <van-icon name="warn-o" size="24" color="#999" />
        <span>加载失败</span>
        <span class="retry" @click="loadTrend">点击重试</span>
      </div>
      <div v-else class="chart-placeholder" ref="chartRef">
        <van-loading size="24px" vertical>加载图表...</van-loading>
      </div>
    </div>

    <!-- 月度统计 -->
    <div class="monthly-card">
      <div class="card-header">
        <span class="title">月度统计</span>
        <div class="year-select" @click="showYearPicker = true">
          {{ currentYear }}年
          <van-icon name="arrow-down" />
        </div>
      </div>
      <van-loading v-if="monthlyLoading" class="loading-center" />
      <div v-else class="monthly-list">
        <div
          class="monthly-item"
          v-for="item in monthlyStats"
          :key="item.month"
          @click="showMonthlyDetail(item)"
        >
          <div class="month-info">
            <span class="month">{{ item.month }}</span>
            <span class="order-count">{{ item.orderCount || 0 }}笔订单</span>
          </div>
          <div class="amount-info">
            <span class="total">¥{{ formatAmount(item.income) }}</span>
            <van-icon name="arrow" />
          </div>
        </div>
        <van-empty v-if="monthlyStats.length === 0" description="暂无统计数据" />
      </div>
    </div>

    <!-- 收入明细 -->
    <div class="records-card">
      <div class="card-header">
        <span class="title">收入明细</span>
      </div>
      <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
        <van-list
          v-model:loading="loading"
          :finished="finished"
          finished-text="没有更多了"
          @load="onLoad"
        >
          <div class="record-item" v-for="item in records" :key="item.id">
            <div class="record-left">
              <div class="house-title">{{ item.houseTitle || '未知房源' }}</div>
              <div class="meta">
                <span>{{ item.payerName || '未知' }}</span>
                <span class="divider">|</span>
                <span>{{ item.payTypeName }}</span>
              </div>
              <div class="time">{{ formatDateTime(item.payTime) }}</div>
            </div>
            <div class="record-right">
              <span class="amount">+¥{{ formatAmount(item.payAmount) }}</span>
            </div>
          </div>
          <van-empty v-if="records.length === 0 && finished" description="暂无收入记录" />
        </van-list>
      </van-pull-refresh>
    </div>

    <!-- 年份选择器 -->
    <van-popup v-model:show="showYearPicker" position="bottom" round>
      <van-picker
        :columns="yearColumns"
        @confirm="onYearConfirm"
        @cancel="showYearPicker = false"
      />
    </van-popup>

    <!-- 月度详情弹窗 -->
    <van-popup v-model:show="monthlyDetailVisible" position="bottom" round>
      <div class="monthly-detail-panel" v-if="currentMonthly">
        <div class="panel-header">
          <span>{{ currentMonthly.month }} 收入详情</span>
          <van-icon name="cross" @click="monthlyDetailVisible = false" />
        </div>
        <div class="panel-body">
          <div class="detail-row">
            <span class="label">总收入</span>
            <span class="value">¥{{ formatAmount(currentMonthly.income) }}</span>
          </div>
          <div class="detail-row">
            <span class="label">订单数</span>
            <span class="value">{{ currentMonthly.orderCount || 0 }}笔</span>
          </div>
          <div class="detail-divider"></div>
          <div class="detail-row">
            <span class="label">租金收入</span>
            <span class="value">¥{{ formatAmount(currentMonthly.rentIncome) }}</span>
          </div>
          <div class="detail-row">
            <span class="label">押金收入</span>
            <span class="value">¥{{ formatAmount(currentMonthly.depositIncome) }}</span>
          </div>
          <div class="detail-row">
            <span class="label">其他收入</span>
            <span class="value">¥{{ formatAmount(currentMonthly.otherIncome) }}</span>
          </div>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { showToast } from 'vant'
import {
  getIncomeOverview,
  getIncomeRecords,
  getIncomeMonthlyStats,
  getIncomeTrend
} from '@/api/bill'
import { createRecoverableAsyncComponent } from '@/utils/runtimeRecovery'

// 图表组件懒加载，优化首访性能
const LazyIncomeChart = createRecoverableAsyncComponent(
  () => import('./IncomeChart.vue'),
  {
    componentName: 'IncomeChart',
    onPermanentError: () => {
      chartVisible.value = false
      chartError.value = true
    }
  }
)

// 概览数据
const overview = ref({
  totalIncome: 0,
  monthIncome: 0,
  monthOrderCount: 0,
  pendingAmount: 0,
  pendingCount: 0,
  todayIncome: 0,
  yesterdayIncome: 0
})

// 趋势数据
const trendDays = ref(7)
const trendData = ref({ dates: [], amounts: [], counts: [] })
const chartRef = ref(null)
const chartVisible = ref(false)
const chartError = ref(false)

// 月度统计
const currentYear = ref(new Date().getFullYear())
const monthlyStats = ref([])
const monthlyLoading = ref(false)
const showYearPicker = ref(false)
const monthlyDetailVisible = ref(false)
const currentMonthly = ref(null)

// 收入明细列表
const records = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const pageNo = ref(1)
const pageSize = 10

// 年份选择器列
const yearColumns = computed(() => {
  const currentY = new Date().getFullYear()
  const years = []
  for (let y = currentY; y >= currentY - 5; y--) {
    years.push({ text: `${y}年`, value: y })
  }
  return years
})

const formatAmount = (amount) => {
  if (amount === null || amount === undefined || amount === '') return '0.00'
  const num = Number(amount)
  if (Number.isNaN(num)) return '0.00'
  return num.toFixed(2)
}

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  return String(dateStr).slice(0, 16).replace('T', ' ')
}

// 加载概览数据
const loadOverview = async () => {
  try {
    const res = await getIncomeOverview()
    overview.value = res.data || {}
  } catch (error) {
    console.error('加载概览失败', error)
  }
}

// 加载趋势数据
const loadTrend = async () => {
  chartVisible.value = false
  chartError.value = false
  try {
    const res = await getIncomeTrend(trendDays.value)
    trendData.value = res.data || { dates: [], amounts: [], counts: [] }
    chartVisible.value = true
  } catch (error) {
    console.error('加载趋势失败', error)
    chartError.value = true
  }
}

// 切换趋势天数
const changeTrendDays = (days) => {
  trendDays.value = days
  loadTrend()
}

// 加载月度统计
const loadMonthlyStats = async () => {
  monthlyLoading.value = true
  try {
    const res = await getIncomeMonthlyStats(currentYear.value)
    monthlyStats.value = res.data || []
  } catch (error) {
    console.error('加载月度统计失败', error)
  } finally {
    monthlyLoading.value = false
  }
}

// 年份选择确认
const onYearConfirm = ({ selectedOptions }) => {
  const selected = selectedOptions[0]
  currentYear.value = selected.value
  showYearPicker.value = false
  loadMonthlyStats()
}

// 显示月度详情
const showMonthlyDetail = (item) => {
  currentMonthly.value = item
  monthlyDetailVisible.value = true
}

// 加载收入明细
const onLoad = async () => {
  try {
    const params = {
      pageNo: pageNo.value,
      pageSize
    }
    const res = await getIncomeRecords(params)
    const page = res.data || {}
    const newRecords = page.records || []

    if (refreshing.value) {
      records.value = []
      refreshing.value = false
    }

    records.value.push(...newRecords)
    loading.value = false

    if (newRecords.length < pageSize) {
      finished.value = true
    } else {
      pageNo.value += 1
    }
  } catch (error) {
    loading.value = false
    finished.value = true
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  pageNo.value = 1
  onLoad()
}

onMounted(() => {
  loadOverview()
  loadTrend()
  loadMonthlyStats()
})
</script>

<style lang="scss" scoped>
.income-page {
  min-height: 100vh;
  background: $background-color;
  padding-bottom: 20px;
}

.overview-card {
  margin: 12px;
  background: linear-gradient(135deg, $primary-color 0%, $primary-color-light 100%);
  border-radius: 12px;
  padding: 16px;
  color: #fff;

  .overview-item {
    margin-bottom: 12px;

    .label {
      font-size: 12px;
      opacity: 0.9;
    }

    .amount {
      font-size: 24px;
      font-weight: 600;
      display: block;
      margin-top: 4px;

      &.primary {
        color: #fff;
      }

      &.warning {
        color: #ffd700;
      }
    }

    &.small {
      .amount {
        font-size: 18px;
      }
    }

    .count {
      font-size: 11px;
      opacity: 0.8;
      margin-left: 4px;
    }
  }

  .overview-row {
    display: flex;
    gap: 16px;

    .overview-item {
      flex: 1;
      background: rgba(255, 255, 255, 0.15);
      border-radius: 8px;
      padding: 10px;
      margin-bottom: 0;

      &:not(:last-child) {
        margin-right: 8px;
      }
    }
  }
}

.trend-card {
  margin: 12px;
  background: #fff;
  border-radius: 12px;
  padding: 12px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;

    .title {
      font-size: 15px;
      font-weight: 600;
      color: $text-color;
    }

    .tabs {
      display: flex;
      gap: 8px;

      span {
        padding: 4px 10px;
        font-size: 12px;
        border-radius: 12px;
        background: $background-color;
        color: $text-color-secondary;

        &.active {
          background: $primary-color;
          color: #fff;
        }
      }
    }
  }

  .chart-container,
  .chart-placeholder {
    height: 180px;
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .chart-error {
    height: 180px;
    width: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 8px;
    color: $text-color-secondary;
    font-size: 13px;

    .retry {
      color: $primary-color;
      cursor: pointer;
      margin-top: 4px;
    }
  }
}

.monthly-card {
  margin: 12px;
  background: $background-color-light;
  border-radius: 12px;
  padding: 12px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;

    .title {
      font-size: 15px;
      font-weight: 600;
      color: $text-color;
    }

    .year-select {
      display: flex;
      align-items: center;
      gap: 4px;
      font-size: 13px;
      color: $text-color-secondary;
    }
  }

  .loading-center {
    display: flex;
    justify-content: center;
    padding: 20px 0;
  }

  .monthly-list {
    max-height: 240px;
    overflow-y: auto;
  }

  .monthly-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 10px 0;
    border-bottom: 1px solid $border-color;

    &:last-child {
      border-bottom: none;
    }

    .month-info {
      .month {
        font-size: 14px;
        color: $text-color;
        font-weight: 500;
      }

      .order-count {
        font-size: 12px;
        color: $text-color-secondary;
        margin-left: 8px;
      }
    }

    .amount-info {
      display: flex;
      align-items: center;
      gap: 4px;

      .total {
        font-size: 14px;
        color: $primary-color;
        font-weight: 500;
      }
    }
  }
}

.records-card {
  margin: 12px;
  background: $background-color-light;
  border-radius: 12px;
  padding: 12px;

  .card-header {
    margin-bottom: 12px;

    .title {
      font-size: 15px;
      font-weight: 600;
      color: $text-color;
    }
  }

  .record-item {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    padding: 10px 0;
    border-bottom: 1px solid $border-color;

    &:last-child {
      border-bottom: none;
    }

    .record-left {
      flex: 1;

      .house-title {
        font-size: 14px;
        color: $text-color;
        font-weight: 500;
        margin-bottom: 4px;
      }

      .meta {
        font-size: 12px;
        color: $text-color-secondary;
        margin-bottom: 2px;

        .divider {
          margin: 0 6px;
          color: $border-color;
        }
      }

      .time {
        font-size: 11px;
        color: $text-color-secondary;
      }
    }

    .record-right {
      .amount {
        font-size: 16px;
        color: $primary-color;
        font-weight: 600;
      }
    }
  }
}

.monthly-detail-panel {
  padding: 16px;

  .panel-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 16px;
    font-weight: 600;
    margin-bottom: 16px;
  }

  .panel-body {
    .detail-row {
      display: flex;
      justify-content: space-between;
      padding: 8px 0;

      .label {
        color: $text-color-secondary;
        font-size: 14px;
      }

      .value {
        color: $text-color;
        font-size: 14px;
        font-weight: 500;
      }
    }

    .detail-divider {
      height: 1px;
      background: $border-color;
      margin: 8px 0;
    }
  }
}
</style>
