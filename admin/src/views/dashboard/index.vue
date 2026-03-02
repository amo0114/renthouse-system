<template>
  <div class="dashboard-container">
    <!-- 统计卡片 -->
    <el-row :gutter="20">
      <el-col :span="6" v-for="item in statisticsCards" :key="item.title">
        <el-card shadow="hover" class="statistics-card">
          <div class="card-content">
            <div class="card-icon" :style="{ backgroundColor: item.color }">
              <el-icon :size="28"><component :is="item.icon" /></el-icon>
            </div>
            <div class="card-info">
              <div class="card-value">{{ item.value }}</div>
              <div class="card-title">{{ item.title }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 图表区域 -->
    <el-row :gutter="20" class="mt-20">
      <el-col :span="16">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>数据趋势</span>
              <el-radio-group v-model="trendType" size="small" @change="fetchTrendData">
                <el-radio-button label="week">近7天</el-radio-button>
                <el-radio-button label="month">近30天</el-radio-button>
              </el-radio-group>
            </div>
          </template>
          <div ref="trendChartRef" style="height: 350px"></div>
        </el-card>
      </el-col>
      
      <el-col :span="8">
        <el-card>
          <template #header>
            <span>房源状态分布</span>
          </template>
          <div ref="pieChartRef" style="height: 350px"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 待办事项 -->
    <el-row :gutter="20" class="mt-20">
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="flex-between">
              <span>待审核房源</span>
              <el-button link type="primary" @click="router.push('/house/audit')">
                查看全部
              </el-button>
            </div>
          </template>
          <el-table :data="pendingHouses" stripe size="small">
            <el-table-column prop="title" label="房源标题" show-overflow-tooltip />
            <el-table-column prop="rent" label="月租金" width="100" align="right">
              <template #default="{ row }">
                <span class="price-text">¥{{ row.rent }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="提交时间" width="160">
              <template #default="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="goHouseDetail(row.id)">
                  审核
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="flex-between">
              <span>待处理报修</span>
              <el-button link type="primary" @click="router.push('/repair')">
                查看全部
              </el-button>
            </div>
          </template>
          <el-table :data="pendingRepairs" stripe size="small">
            <el-table-column prop="title" label="报修标题" show-overflow-tooltip />
            <el-table-column prop="type" label="类型" width="100">
              <template #default="{ row }">
                {{ repairTypeMap[row.type] }}
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="报修时间" width="160">
              <template #default="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="router.push('/repair')">
                  处理
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { getStatistics, getTrendData } from '@/api/dashboard'
import { getPendingHouseList } from '@/api/house'
import { getRepairPage } from '@/api/repair'
import { formatDateTime, repairTypeMap } from '@/utils/format'
import { User, House, Document, Money } from '@element-plus/icons-vue'

const router = useRouter()

// 统计数据
const statisticsCards = ref([
  { title: '总用户数', value: 0, icon: 'User', color: '#409eff' },
  { title: '房源数量', value: 0, icon: 'House', color: '#67c23a' },
  { title: '有效合同', value: 0, icon: 'Document', color: '#e6a23c' },
  { title: '本月收入', value: '¥0', icon: 'Money', color: '#f56c6c' }
])

// 趋势图
const trendType = ref('week')
const trendChartRef = ref()
let trendChart = null

// 饼图
const pieChartRef = ref()
let pieChart = null

// 待处理数据
const pendingHouses = ref([])
const pendingRepairs = ref([])

// 初始化趋势图
function initTrendChart() {
  if (trendChartRef.value) {
    trendChart = echarts.init(trendChartRef.value)
    const option = {
      tooltip: {
        trigger: 'axis'
      },
      legend: {
        data: ['新增用户', '新增房源', '新签合同'],
        top: 0,
        left: 'center'
      },
      grid: {
        top: 35,
        left: '3%',
        right: '4%',
        bottom: '3%',
        containLabel: true
      },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: []
      },
      yAxis: {
        type: 'value'
      },
      series: [
        {
          name: '新增用户',
          type: 'line',
          smooth: true,
          data: []
        },
        {
          name: '新增房源',
          type: 'line',
          smooth: true,
          data: []
        },
        {
          name: '新签合同',
          type: 'line',
          smooth: true,
          data: []
        }
      ]
    }
    trendChart.setOption(option)
  }
}

// 初始化饼图
function initPieChart() {
  if (pieChartRef.value) {
    pieChart = echarts.init(pieChartRef.value)
    const option = {
      tooltip: {
        trigger: 'item'
      },
      legend: {
        bottom: '5%',
        left: 'center'
      },
      series: [
        {
          name: '房源状态',
          type: 'pie',
          radius: ['40%', '70%'],
          avoidLabelOverlap: false,
          itemStyle: {
            borderRadius: 10,
            borderColor: '#fff',
            borderWidth: 2
          },
          label: {
            show: false,
            position: 'center'
          },
          emphasis: {
            label: {
              show: true,
              fontSize: 20,
              fontWeight: 'bold'
            }
          },
          labelLine: {
            show: false
          },
          data: [
            { value: 0, name: '已发布', itemStyle: { color: '#67c23a' } },
            { value: 0, name: '审核中', itemStyle: { color: '#e6a23c' } },
            { value: 0, name: '已租出', itemStyle: { color: '#409eff' } },
            { value: 0, name: '已下架', itemStyle: { color: '#909399' } }
          ]
        }
      ]
    }
    pieChart.setOption(option)
  }
}

// 获取统计数据
async function fetchStatistics() {
  try {
    const res = await getStatistics()
    const data = res.data || {}
    statisticsCards.value[0].value = data.totalUsers || 0
    statisticsCards.value[1].value = data.totalHouses || 0
    statisticsCards.value[2].value = data.activeAgreements || 0
    statisticsCards.value[3].value = `¥${(data.monthlyIncome || 0).toLocaleString()}`
    
    // 更新饼图数据
    if (pieChart && data.houseStatus) {
      pieChart.setOption({
        series: [{
          data: [
            { value: data.houseStatus.published || 0, name: '已发布', itemStyle: { color: '#67c23a' } },
            { value: data.houseStatus.pending || 0, name: '审核中', itemStyle: { color: '#e6a23c' } },
            { value: data.houseStatus.rented || 0, name: '已租出', itemStyle: { color: '#409eff' } },
            { value: data.houseStatus.offline || 0, name: '已下架', itemStyle: { color: '#909399' } }
          ]
        }]
      })
    }
  } catch (error) {
    console.error('获取统计数据失败:', error)
  }
}

// 获取趋势数据
async function fetchTrendData() {
  try {
    const res = await getTrendData({ type: trendType.value })
    const data = res.data || {}
    if (trendChart) {
      trendChart.setOption({
        xAxis: { data: data.dates || [] },
        series: [
          { data: data.users || [] },
          { data: data.houses || [] },
          { data: data.agreements || [] }
        ]
      })
    }
  } catch (error) {
    console.error('获取趋势数据失败:', error)
  }
}

// 获取待审核房源
async function fetchPendingHouses() {
  try {
    const res = await getPendingHouseList({ pageNo: 1, pageSize: 5 })
    pendingHouses.value = res.data?.list || []
  } catch (error) {
    console.error('获取待审核房源失败:', error)
  }
}

// 获取待处理报修
async function fetchPendingRepairs() {
  try {
    const res = await getRepairPage({ status: 0, pageNo: 1, pageSize: 5 })
    pendingRepairs.value = res.data?.records || []
  } catch (error) {
    console.error('获取待处理报修失败:', error)
  }
}

function goHouseDetail(id) {
  router.push(`/house/detail/${id}`)
}

// 处理窗口大小变化
function handleResize() {
  trendChart?.resize()
  pieChart?.resize()
}

onMounted(() => {
  initTrendChart()
  initPieChart()
  fetchStatistics()
  fetchTrendData()
  fetchPendingHouses()
  fetchPendingRepairs()
  
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  pieChart?.dispose()
})
</script>

<style lang="scss" scoped>
.dashboard-container {
  .statistics-card {
    .card-content {
      display: flex;
      align-items: center;
      
      .card-icon {
        width: 60px;
        height: 60px;
        border-radius: 10px;
        display: flex;
        align-items: center;
        justify-content: center;
        color: #fff;
      }
      
      .card-info {
        margin-left: 15px;
        
        .card-value {
          font-size: 28px;
          font-weight: bold;
          color: #303133;
          
          .dark & {
            color: #fff;
          }
        }
        
        .card-title {
          font-size: 14px;
          color: #909399;
          margin-top: 5px;
        }
      }
    }
  }
  
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }
}
</style>
