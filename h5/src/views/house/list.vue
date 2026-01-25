<template>
  <div class="house-list-page">
    <van-nav-bar 
      title="房源列表" 
      left-arrow 
      fixed 
      placeholder 
      :border="false"
      @click-left="router.back()" 
      style="z-index: 101;"
    />

    <div 
      class="filter-bar-wrapper"
      :class="{ hidden: !showFilterBar }"
    >
      <van-dropdown-menu active-color="#16a085" ref="dropdownRef">
        <van-dropdown-item 
          v-model="filterValues.area" 
          :options="areaOptions"
          @change="onFilterChange"
          teleport="body" 
        />
        <van-dropdown-item 
          v-model="filterValues.priceKey" 
          :options="priceOptions"
          @change="onFilterChange"
          teleport="body"
        />

        <van-dropdown-item 
          v-model="filterValues.roomType" 
          :options="typeOptions"
          @change="onFilterChange"
          teleport="body"
        />

        <van-dropdown-item title="筛选" ref="moreFilterRef" teleport="body">
          <div class="more-filter">
             </div>
        </van-dropdown-item>
      </van-dropdown-menu>
    </div>

    <div class="filter-bar-placeholder"></div>

    <div class="result-bar">
      <span class="count">共找到 <em>{{ total }}</em> 套好房</span>
      <span 
        v-if="hasAnyFilter" 
        class="clear-btn" 
        @click="clearAllFilter"
      >
        清空筛选
      </span>
    </div>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div
          class="house-card"
          v-for="house in list"
          :key="house.id"
          @click="goDetail(house.id)"
        >
          <div class="card-cover">
            <van-image 
              :src="house.coverImage" 
              fit="cover" 
              lazy-load
              class="cover-img"
            />
            <div 
              class="fav-btn" 
              :class="{ active: house.isFavorite }"
              @click.stop="toggleFavorite(house)"
            >
              <van-icon :name="house.isFavorite ? 'like' : 'like-o'" />
            </div>
          </div>
          
          <div class="card-info">
            <div class="main-info">
              <div class="title">{{ house.title }}</div>
              <div class="desc">
                {{ house.area }}㎡ / {{ house.district }} / {{ house.roomType }}
              </div>
              <div class="tags">
                <span 
                  class="tag" 
                  v-for="tag in house.tags" 
                  :key="tag"
                >{{ tag }}</span>
              </div>
            </div>
            
            <div class="price-row">
              <div class="price">
                <span class="currency">¥</span>
                <span class="num">{{ house.monthlyRent }}</span>
                <span class="unit">/月</span>
              </div>
            </div>
          </div>
        </div>

        <van-empty 
          v-if="!loading && list.length === 0" 
          description="暂无符合条件的房源"
          image="search"
        />
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'

const router = useRouter()
const moreFilterRef = ref(null)
const dropdownRef = ref(null)

// ========== 1. 智能显隐逻辑 (防抖优化) ==========
const showFilterBar = ref(true)
let lastScrollTop = 0
let scrollTimer = null
const SCROLL_THRESHOLD = 15

const handleScroll = () => {
  if (scrollTimer) clearTimeout(scrollTimer)
  
  scrollTimer = setTimeout(() => {
    const currentScrollTop = window.scrollY || document.documentElement.scrollTop
    const scrollDelta = currentScrollTop - lastScrollTop
    
    // 顶部 60px 内始终显示
    if (currentScrollTop < 60) {
      showFilterBar.value = true
    } 
    // 上滑或下拉：显示
    else if (scrollDelta < -5) {
      showFilterBar.value = true
    } 
    // 下滑超过阈值：隐藏
    else if (scrollDelta > SCROLL_THRESHOLD) {
      showFilterBar.value = false
    }
    
    lastScrollTop = currentScrollTop
  }, 16)
}

onMounted(() => {
  window.addEventListener('scroll', handleScroll, { passive: true })
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
  if (scrollTimer) clearTimeout(scrollTimer)
})

// ========== 2. 数据与状态 ==========
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const page = ref(1)
const total = ref(0)

const filterValues = reactive({
  area: '',
  priceKey: '',
  roomType: '',
  orientation: '',
  features: [],
})

const tempMoreFilter = reactive({
  orientation: '',
  features: [],
})

// ========== 3. 选项数据配置 ==========
const areaOptions = [
  { text: '区域', value: '' },
  { text: '朝阳区', value: '朝阳区' },
  { text: '海淀区', value: '海淀区' },
  { text: '西城区', value: '西城区' },
  { text: '丰台区', value: '丰台区' },
]

const priceOptions = [
  { text: '租金', value: '' },
  { text: '1500以下', value: 'p1' },
  { text: '1500-3000', value: 'p2' },
  { text: '3000-5000', value: 'p3' },
  { text: '5000以上', value: 'p4' },
]

const typeOptions = [
  { text: '户型', value: '' },
  { text: '一室', value: '1室' },
  { text: '二室', value: '2室' },
  { text: '三室', value: '3室' },
  { text: '三室+', value: '3室+' },
]

const orientationOptions = [
  { text: '不限', value: '' },
  { text: '东', value: '东' },
  { text: '南', value: '南' },
  { text: '西', value: '西' },
  { text: '北', value: '北' },
]

const featureOptions = ['近地铁', '精装修', '独卫', '可养宠', '有电梯']

const priceRangeMap = {
  p1: { min: 0, max: 1500 },
  p2: { min: 1500, max: 3000 },
  p3: { min: 3000, max: 5000 },
  p4: { min: 5000, max: null },
}

const hasAnyFilter = computed(() => {
  return filterValues.area || filterValues.priceKey || filterValues.roomType || filterValues.orientation || filterValues.features.length > 0
})

const priceRange = computed(() => priceRangeMap[filterValues.priceKey] || null)

// ========== 4. 业务逻辑方法 ==========
const onFilterChange = () => refreshList()

const toggleFeature = (feature) => {
  const index = tempMoreFilter.features.indexOf(feature)
  index > -1 ? tempMoreFilter.features.splice(index, 1) : tempMoreFilter.features.push(feature)
}

const resetMoreFilter = () => {
  tempMoreFilter.orientation = ''
  tempMoreFilter.features = []
}

const confirmMoreFilter = () => {
  filterValues.orientation = tempMoreFilter.orientation
  filterValues.features = [...tempMoreFilter.features]
  moreFilterRef.value?.toggle()
  refreshList()
}

const clearAllFilter = () => {
  filterValues.area = ''
  filterValues.priceKey = ''
  filterValues.roomType = ''
  filterValues.orientation = ''
  filterValues.features = []
  tempMoreFilter.orientation = ''
  tempMoreFilter.features = []
  refreshList()
}

const refreshList = () => {
  list.value = []
  page.value = 1
  finished.value = false
  loading.value = true
  onLoad()
}

const onLoad = () => {
  loading.value = true
  // 模拟接口延迟
  setTimeout(() => {
    const mockData = generateMockData()
    // 前端模拟筛选逻辑
    const filteredData = mockData.filter(item => {
      if (filterValues.area && item.district !== filterValues.area) return false
      if (priceRange.value) {
        const { min, max } = priceRange.value
        if (min !== null && item.monthlyRent < min) return false
        if (max !== null && item.monthlyRent > max) return false
      }
      if (filterValues.roomType && !item.roomType.startsWith(filterValues.roomType.replace('+',''))) return false
      if (filterValues.orientation && item.orientation !== filterValues.orientation) return false
      if (filterValues.features.length > 0 && !filterValues.features.every(f => item.tags.includes(f))) return false
      return true
    })

    const pageSize = 10
    const start = (page.value - 1) * pageSize
    list.value.push(...filteredData.slice(start, start + pageSize))
    total.value = filteredData.length
    loading.value = false
    page.value++
    
    if (list.value.length >= filteredData.length) finished.value = true
  }, 600)
}

const generateMockData = () => {
  const allTags = ['近地铁', '精装修', '独卫', '可养宠', '有电梯']
  const districts = ['朝阳区', '海淀区', '西城区', '丰台区']
  const roomTypes = ['1室1厅', '2室1厅', '2室2厅', '3室2厅', '4室2厅']
  const orientations = ['东', '南', '西', '北']
  
  return Array.from({ length: 50 }, (_, i) => ({
    id: i + 1,
    title: `精装修${roomTypes[i % 5]} 近地铁 拎包入住`,
    coverImage: `https://picsum.photos/400/300?random=${i + 1}`,
    district: districts[i % 4],
    area: 40 + (i % 60),
    roomType: roomTypes[i % 5],
    orientation: orientations[i % 4],
    monthlyRent: 2000 + (i * 100) + Math.floor(Math.random() * 500),
    tags: allTags.slice(0, 1 + (i % 4)),
    isFavorite: false,
  }))
}

const onRefresh = () => {
  finished.value = false
  list.value = []
  page.value = 1
  setTimeout(() => { onLoad(); refreshing.value = false }, 500)
}

const toggleFavorite = (house) => {
  house.isFavorite = !house.isFavorite
  showToast(house.isFavorite ? '已收藏' : '取消收藏')
}

const goDetail = (id) => router.push(`/house/${id}`)
</script>

<style lang="scss" scoped>
$primary: #16a085;
$bg-color: #f7f8fa;
$filterHeight: 48px;

.house-list-page {
  min-height: 100vh;
  background: $bg-color;
  padding-bottom: env(safe-area-inset-bottom);
}

// ========== 筛选栏：核心修复逻辑 ==========
.filter-bar-wrapper {
  position: fixed;
  // 1. 动态计算：高度 - 1px，形成物理重叠
  top: calc(var(--van-nav-bar-height) - 1px);
  left: 0;
  right: 0;
  z-index: 100; // 比 NavBar 低
  background: #fff;
  
  // 2. 底部加实线，替代模糊阴影，视觉更扎实
  border-bottom: 1px solid #ebedf0;
  
  // 3. 显隐过渡
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
  transform: translateY(0);
  opacity: 1;
  visibility: visible;
  
  &.hidden {
    transform: translateY(-100%);
    opacity: 0;
    visibility: hidden;
  }
  
  // ★★★ 4. 物理填缝剂：向上延伸 2px 的白块 ★★★
  &::before {
    content: '';
    position: absolute;
    top: -2px; left: 0; right: 0; height: 2px;
    background: #fff;
    z-index: 1;
  }
}

// 占位块
.filter-bar-placeholder {
  height: $filterHeight;
  background: $bg-color;
}

// 覆盖 Vant 下拉菜单样式，使其扁平化
:deep(.van-dropdown-menu__bar) {
  box-shadow: none;
  height: $filterHeight;
}

// ========== 结果统计 ==========
.result-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
  background: $bg-color;
  
  .count {
    font-size: 13px;
    color: #969799;
    em {
      color: $primary;
      font-weight: 600;
      font-style: normal;
      margin: 0 2px;
    }
  }
  
  .clear-btn {
    font-size: 13px;
    color: $primary;
    font-weight: 500;
  }
}

// ========== 极简房源卡片 (仿贝壳/安居客风格) ==========
.house-card {
  display: flex;
  background: #fff;
  padding: 16px; // 不使用 margin 卡片，而是通栏或者大 padding
  margin-bottom: 2px; // 细微间隔
  
  // 点击反馈
  &:active {
    background-color: #f9f9f9;
  }

  // 左侧图片
  .card-cover {
    position: relative;
    width: 110px;
    height: 82px;
    flex-shrink: 0;
    border-radius: 6px;
    overflow: hidden;
    background: #f0f0f0;

    .cover-img {
      width: 100%;
      height: 100%;
    }
    
    // 收藏按钮 (更小巧)
    .fav-btn {
      position: absolute;
      top: 4px; left: 4px;
      padding: 4px;
      background: rgba(0,0,0,0.3);
      border-radius: 50%;
      color: #fff;
      display: flex;
      font-size: 12px;
      
      &.active {
        color: #ff525d;
        background: #fff;
      }
    }
  }

  // 右侧内容
  .card-info {
    flex: 1;
    margin-left: 12px;
    display: flex;
    flex-direction: column;
    justify-content: space-between;

    .title {
      font-size: 15px;
      font-weight: 600;
      color: #323233;
      line-height: 1.4;
      
      // 两行省略
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .desc {
      font-size: 12px;
      color: #969799;
      margin-top: 4px;
    }

    .tags {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      margin-top: 6px;
      
      .tag {
        font-size: 10px;
        padding: 2px 4px;
        background: #f2f3f5;
        color: #646566;
        border-radius: 2px;
      }
    }

    .price-row {
      display: flex;
      align-items: baseline;
      margin-top: 8px;
      
      .price {
        color: #ff525d;
        font-weight: 600;
        
        .currency { font-size: 12px; margin-right: 1px; }
        .num { font-size: 16px; }
        .unit { font-size: 12px; color: #969799; font-weight: normal; margin-left: 1px; }
      }
    }
  }
}

// ========== 更多筛选 Popup ==========
.more-filter {
  padding: 16px;
  
  .filter-group {
    margin-bottom: 24px;
    
    .group-title {
      font-size: 14px;
      font-weight: 600;
      color: #323233;
      margin-bottom: 12px;
    }
    
    .group-options {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 10px;
      
      span {
        display: flex;
        align-items: center;
        justify-content: center;
        height: 32px;
        background: #f7f8fa;
        border-radius: 4px;
        font-size: 12px;
        color: #646566;
        transition: all 0.2s;
        
        &.active {
          background: rgba(22, 160, 133, 0.1);
          color: $primary;
          font-weight: 500;
        }
      }
    }
  }
  
  .filter-footer {
    display: flex;
    gap: 12px;
    margin-top: 32px;
    
    .van-button {
      border-radius: 6px;
      height: 40px;
    }
    
    .van-button--primary {
      background: $primary;
      border-color: $primary;
    }
  }
}
</style>