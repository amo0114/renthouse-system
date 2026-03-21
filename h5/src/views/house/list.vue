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
    >
      <template #right>
        <div class="city-selector" @click="goSelectCity">
          <van-icon name="location-o" size="14" />
          <span class="city-name">{{ currentCityName }}</span>
          <van-icon name="arrow-down" size="10" />
        </div>
      </template>
    </van-nav-bar>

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
            <div class="filter-group">
              <div class="group-title">朝向</div>
              <div class="group-options">
                <span 
                  v-for="opt in orientationOptions" 
                  :key="opt.value"
                  :class="{ active: tempMoreFilter.orientation === opt.value }"
                  @click="tempMoreFilter.orientation = opt.value"
                >
                  {{ opt.text }}
                </span>
              </div>
            </div>

            <div class="filter-group">
              <div class="group-title">装修</div>
              <div class="group-options">
                <span 
                  v-for="opt in decorationOptions" 
                  :key="opt.value"
                  :class="{ active: tempMoreFilter.decoration === opt.value }"
                  @click="tempMoreFilter.decoration = opt.value"
                >
                  {{ opt.text }}
                </span>
              </div>
            </div>

            <div class="filter-group">
              <div class="group-title">付款方式</div>
              <div class="group-options">
                <span 
                  v-for="opt in payMethodOptions" 
                  :key="opt.value"
                  :class="{ active: tempMoreFilter.payMethod === opt.value }"
                  @click="tempMoreFilter.payMethod = opt.value"
                >
                  {{ opt.text }}
                </span>
              </div>
            </div>

            <div class="filter-group">
              <div class="group-title">特色</div>
              <div class="group-options">
                <span 
                  v-for="opt in featureOptions" 
                  :key="opt.value"
                  :class="{ active: tempMoreFilter.features.includes(opt.value) }"
                  @click="toggleFeature(opt.value)"
                >
                  {{ opt.text }}
                </span>
              </div>
            </div>

            <div class="filter-footer">
              <van-button block @click="resetMoreFilter">重置</van-button>
              <van-button block type="primary" @click="confirmMoreFilter">确定</van-button>
            </div>
          </div>
        </van-dropdown-item>
      </van-dropdown-menu>
    </div>

    <div class="filter-bar-placeholder"></div>

    <div class="result-bar">
      <span class="count">已加载 <em>{{ list.length }}</em> 套房源</span>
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
        :loading="loading"
        :finished="finished"
        :immediate-check="true"
        finished-text="没有更多了..."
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
              :src="house.coverUrl" 
              fit="cover" 
              lazy-load
              class="cover-img"
            />
          </div>
          
          <div class="card-info">
            <div class="main-info">
              <div class="title">{{ house.title }}</div>
              <div class="desc">
                {{ house.area }}㎡ / {{ house.district }} / {{ house.roomNum }}室{{ house.hallNum }}厅{{ house.toiletNum }}卫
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
                <span class="num">{{ house.rent }}</span>
                <span class="unit">/月</span>
              </div>
              <div class="meta-info">
                <span class="meta-item">
                  <van-icon name="eye-o" />
                  {{ house.viewCount || 0 }}
                </span>
                <span class="meta-item">
                  <van-icon name="star-o" />
                  {{ house.collectCount || 0 }}
                </span>
              </div>
            </div>
          </div>
        </div>

        <van-empty
          v-if="!loading && list.length === 0"
          description="暂无符合条件的房源"
          image="search"
        >
          <template #description>
            <p class="empty-tip">当前城市「{{ currentCityName }}」暂无房源</p>
          </template>
          <van-button round type="primary" size="small" @click="goSelectCity">
            切换城市
          </van-button>
        </van-empty>
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, onActivated, nextTick } from 'vue'
import { useRouter, useRoute, onBeforeRouteLeave } from 'vue-router'
import { useHouseList } from '@/usecases/house/useHouseList'
import { useCityStore } from '@/stores/city'
import { getDistrictTree } from '@/api/map'

defineOptions({
  name: 'HouseList'
})

const router = useRouter()
const route = useRoute()
const cityStore = useCityStore()
const { fetchHouseList, fetchDictOptions } = useHouseList()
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

const loadDicts = async () => {
  try {
    // 1. 加载朝向字典
    const orientationList = await fetchDictOptions('orientation')
    orientationOptions.value = [{ text: '不限', value: '' }, ...orientationList]

    // 2. 加载装修字典
    decorationOptions.value = await fetchDictOptions('decoration')

    // 3. 加载付款方式字典
    payMethodOptions.value = await fetchDictOptions('pay_method')

    // 4. 加载配套设施字典 (特色)
    featureOptions.value = await fetchDictOptions('facility')
  } catch (error) {
    console.error('字典加载失败', error)
  }
}

onMounted(() => {
  window.addEventListener('scroll', handleScroll, { passive: true })
  loadDicts()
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
const cursorTime = ref(null)
const cursorId = ref(null)
const savedScrollTop = ref(0)
const needRestoreAfterLoad = ref(false)
const HOUSE_LIST_SCROLL_KEY = 'h5_house_list_scroll_top'
const HOUSE_LIST_RESTORE_FLAG_KEY = 'h5_house_list_restore_from_detail'

const filterValues = reactive({
  city: '',
  cityAdcode: '',
  keyword: '',
  area: '',          // 区域 adcode
  areaName: '',       // 区域名称
  priceKey: '',
  roomType: '',
  orientation: '',
  decoration: '',
  payMethod: '',
  features: [],
})

const tempMoreFilter = reactive({
  orientation: '',
  decoration: '',
  payMethod: '',
  features: [],
})

// ========== 3. 选项数据配置 ==========
const areaOptions = ref([{ text: '区域', value: '' }])

const priceOptions = [
  { text: '租金', value: '' },
  { text: '1500以下', value: 'p1' },
  { text: '1500-3000', value: 'p2' },
  { text: '3000-5000', value: 'p3' },
  { text: '5000-8000', value: 'p4' },
  { text: '8000以上', value: 'p5' },
]

// 对应后端 parsing 逻辑: "X室" -> roomNum=X, "X室+" -> roomNum>=X
const typeOptions = [
  { text: '户型', value: '' },
  { text: '一室', value: '1室' },
  { text: '二室', value: '2室' },
  { text: '三室', value: '3室' },
  { text: '四室及以上', value: '4室+' },
]

const orientationOptions = ref([
  { text: '不限', value: '' },
])

const decorationOptions = ref([])
const payMethodOptions = ref([])

// 需与数据库 sys_dict 中 facility 字典项的 value 保持一致
const featureOptions = ref([])

const priceRangeMap = {
  p1: { min: 0, max: 1500 },
  p2: { min: 1500, max: 3000 },
  p3: { min: 3000, max: 5000 },
  p4: { min: 5000, max: 8000 },
  p5: { min: 8000, max: null },
}

const hasAnyFilter = computed(() => {
  return filterValues.keyword || filterValues.area || filterValues.priceKey || filterValues.roomType ||
         filterValues.orientation || filterValues.decoration || filterValues.payMethod ||
         filterValues.features.length > 0
})

const priceRange = computed(() => priceRangeMap[filterValues.priceKey] || null)
const selectedCity = computed(() => filterValues.city || cityStore.currentCity)
const currentCityName = computed(() => cityStore.displayName || cityStore.currentCity)

const goSelectCity = () => router.push('/city/select')

// ========== 4. 业务逻辑方法 ==========
const onFilterChange = () => {
  // 区域选择变化时，同步更新 areaName
  if (filterValues.area) {
    const selectedOption = areaOptions.value.find(opt => opt.value === filterValues.area)
    filterValues.areaName = selectedOption?.name || ''
  } else {
    filterValues.areaName = ''
  }
  refreshList()
}

const toggleFeature = (featureValue) => {
  const index = tempMoreFilter.features.indexOf(featureValue)
  index > -1 ? tempMoreFilter.features.splice(index, 1) : tempMoreFilter.features.push(featureValue)
}

const resetMoreFilter = () => {
  tempMoreFilter.orientation = ''
  tempMoreFilter.decoration = ''
  tempMoreFilter.payMethod = ''
  tempMoreFilter.features = []
}

const confirmMoreFilter = () => {
  filterValues.orientation = tempMoreFilter.orientation
  filterValues.decoration = tempMoreFilter.decoration
  filterValues.payMethod = tempMoreFilter.payMethod
  filterValues.features = [...tempMoreFilter.features]
  moreFilterRef.value?.toggle()
  refreshList()
}

const clearAllFilter = () => {
  filterValues.keyword = ''
  filterValues.area = ''
  filterValues.priceKey = ''
  filterValues.roomType = ''
  filterValues.orientation = ''
  filterValues.decoration = ''
  filterValues.payMethod = ''
  filterValues.features = []
  
  tempMoreFilter.orientation = ''
  tempMoreFilter.decoration = ''
  tempMoreFilter.payMethod = ''
  tempMoreFilter.features = []
  refreshList()
}

const refreshList = () => {
  list.value = []
  cursorTime.value = null
  cursorId.value = null
  finished.value = false
  savedScrollTop.value = 0
  needRestoreAfterLoad.value = false
  sessionStorage.removeItem(HOUSE_LIST_SCROLL_KEY)
  sessionStorage.removeItem(HOUSE_LIST_RESTORE_FLAG_KEY)
  // 同步筛选条件到 URL
  syncFilterToUrl()
  onLoad()
}

const loadAreaOptions = async () => {
  const city = selectedCity.value || '北京'
  try {
    const res = await getDistrictTree({ keywords: city, subdistrict: 1 })
    const districts = Array.isArray(res.data?.children) ? res.data.children : []
    areaOptions.value = [
      { text: '区域', value: '', adcode: '' },
      ...districts.map((item) => ({ text: item.name, value: item.adcode, name: item.name })),
    ]
  } catch (error) {
    areaOptions.value = [{ text: '区域', value: '', adcode: '' }]
  }
}

/**
 * 将筛选条件同步到 URL query 参数
 * 支持分享链接、浏览器历史记录
 */
const syncFilterToUrl = () => {
  const query = {}

  if (filterValues.keyword) query.keyword = filterValues.keyword
  if (filterValues.area) query.area = filterValues.area
  if (filterValues.priceKey) query.price = filterValues.priceKey
  if (filterValues.roomType) query.roomType = filterValues.roomType
  if (filterValues.orientation) query.orientation = filterValues.orientation
  if (filterValues.decoration) query.decoration = filterValues.decoration
  if (filterValues.payMethod) query.payMethod = filterValues.payMethod
  if (filterValues.features.length > 0) query.features = filterValues.features.join(',')

  // 使用 replace 避免产生过多历史记录
  router.replace({ query: Object.keys(query).length > 0 ? query : {} })
}

const onLoad = async () => {
  if (finished.value) {
    return
  }
  // 防止重复加载：如果已经在加载中，直接返回
  if (loading.value) {
    return
  }
  loading.value = true
  try {
    const params = {
      pageSize: 10,
      cursorTime: cursorTime.value || undefined,
      cursorId: cursorId.value || undefined,
      city: filterValues.city || undefined,
      cityAdcode: filterValues.cityAdcode || undefined,
      keyword: filterValues.keyword || undefined,
      district: filterValues.areaName || undefined,
      districtAdcode: filterValues.area || undefined,  // area 现在存储的是 adcode
      roomType: filterValues.roomType || undefined,
      orientation: filterValues.orientation || undefined,
      decoration: filterValues.decoration || undefined,
      payMethod: filterValues.payMethod || undefined,
      minRent: priceRange.value?.min,
      maxRent: priceRange.value?.max,
      features: filterValues.features.length ? filterValues.features : undefined
    }

    const { list: newList, hasMore, nextCursorTime, nextCursorId } = await fetchHouseList(params)

    if (newList.length > 0) {
      list.value.push(...newList)
    }

    cursorTime.value = nextCursorTime
    cursorId.value = nextCursorId
    finished.value = !hasMore
  } catch (error) {
    console.error(error)
    finished.value = true // 出错停止加载
  } finally {
    loading.value = false
    refreshing.value = false
    if (needRestoreAfterLoad.value && list.value.length > 0) {
      restoreListScroll()
      needRestoreAfterLoad.value = false
    }
  }
}

const onRefresh = () => {
  refreshing.value = true
  refreshList()
}

const goDetail = (id) => {
  if (!id) return
  saveListScroll()
  markRestoreFromDetail()
  router.push(`/house/${id}`)
}

const normalizeFeaturesQuery = (value) => {
  if (Array.isArray(value)) {
    return value.map((item) => String(item).trim()).filter(Boolean)
  }
  if (typeof value === 'string') {
    return value.split(',').map((item) => item.trim()).filter(Boolean)
  }
  return []
}

const syncFilterFromRouteQuery = (query = {}) => {
  filterValues.city = typeof query.city === 'string' ? query.city.trim() : (cityStore.selection.cityName || cityStore.currentCity)
  filterValues.cityAdcode = cityStore.selection.cityAdcode || ''
  filterValues.keyword = typeof query.keyword === 'string' ? query.keyword.trim() : ''
  // area 存储 adcode，areaName 存储名称
  const rawDistrict = typeof query.area === 'string' ? query.area : (cityStore.selection.districtName || '')
  filterValues.areaName = extractLastDistrict(rawDistrict)
  filterValues.area = cityStore.selection.districtAdcode || ''
  filterValues.roomType = typeof query.roomType === 'string' ? query.roomType : ''
  filterValues.orientation = typeof query.orientation === 'string' ? query.orientation : ''
  filterValues.decoration = typeof query.decoration === 'string' ? query.decoration : ''
  filterValues.payMethod = typeof query.payMethod === 'string' ? query.payMethod : ''
  filterValues.features = normalizeFeaturesQuery(query.features ?? query.feature)
  // 支持从 URL 恢复价格筛选
  filterValues.priceKey = typeof query.price === 'string' ? query.price : ''

  tempMoreFilter.orientation = filterValues.orientation
  tempMoreFilter.decoration = filterValues.decoration
  tempMoreFilter.payMethod = filterValues.payMethod
  tempMoreFilter.features = [...filterValues.features]
}

/**
 * 从完整行政区划中提取最后一级名称
 * 例如: "云南省曲靖市宣威市" -> "宣威市"
 * 例如: "北京市朝阳区" -> "朝阳区"
 */
const extractLastDistrict = (fullDistrict) => {
  if (!fullDistrict || typeof fullDistrict !== 'string') return ''
  const parts = fullDistrict.split(/[省市区县]/).filter(Boolean)
  if (parts.length === 0) return fullDistrict.trim()
  // 取最后一部分并加上对应的行政区划后缀
  const lastPart = parts[parts.length - 1].trim()
  // 判断原始字符串最后是什么后缀
  if (fullDistrict.endsWith('市')) return lastPart + '市'
  if (fullDistrict.endsWith('区')) return lastPart + '区'
  if (fullDistrict.endsWith('县')) return lastPart + '县'
  return lastPart
}

const buildQuerySignature = (query = {}) => {
  const keys = ['city', 'keyword', 'area', 'roomType', 'orientation', 'decoration', 'payMethod', 'feature', 'features']
  return keys.map((k) => `${k}:${JSON.stringify(query[k] ?? '')}`).join('|')
}

const lastQuerySignature = ref('')
const lastCityAdcode = ref('')

const saveListScroll = () => {
  const top = window.scrollY || document.documentElement.scrollTop || 0
  savedScrollTop.value = top
  sessionStorage.setItem(HOUSE_LIST_SCROLL_KEY, String(top))
}

const markRestoreFromDetail = () => {
  sessionStorage.setItem(HOUSE_LIST_RESTORE_FLAG_KEY, '1')
}

const shouldRestoreFromDetail = () => {
  return sessionStorage.getItem(HOUSE_LIST_RESTORE_FLAG_KEY) === '1'
}

const clearRestoreFromDetail = () => {
  sessionStorage.removeItem(HOUSE_LIST_RESTORE_FLAG_KEY)
}

const readSavedScroll = () => {
  const raw = sessionStorage.getItem(HOUSE_LIST_SCROLL_KEY)
  const value = Number(raw)
  if (Number.isFinite(value) && value > 0) {
    return value
  }
  return 0
}

const restoreListScroll = () => {
  const top = savedScrollTop.value || readSavedScroll()
  if (!top) return

  const apply = () => window.scrollTo(0, top)
  nextTick(() => {
    requestAnimationFrame(() => {
      apply()
      setTimeout(apply, 16)
      setTimeout(apply, 80)
    })
  })
}

onMounted(() => {
  const signature = buildQuerySignature(route.query)
  lastQuerySignature.value = signature
  lastCityAdcode.value = cityStore.selection.cityAdcode || ''
  syncFilterFromRouteQuery(route.query)
  loadAreaOptions()
  if (shouldRestoreFromDetail()) {
    savedScrollTop.value = readSavedScroll()
    if (savedScrollTop.value > 0) {
      needRestoreAfterLoad.value = true
    }
    clearRestoreFromDetail()
  }
  // 首次加载时主动触发数据请求
  if (list.value.length === 0 && !finished.value) {
    onLoad()
  }
})

onActivated(() => {
  // 检测城市变化（从城市选择页返回时刷新）
  const currentCityAdcode = cityStore.selection.cityAdcode || ''
  if (currentCityAdcode !== lastCityAdcode.value) {
    lastCityAdcode.value = currentCityAdcode
    lastQuerySignature.value = ''
    syncFilterFromRouteQuery(route.query)
    loadAreaOptions()
    savedScrollTop.value = 0
    sessionStorage.removeItem(HOUSE_LIST_SCROLL_KEY)
    clearRestoreFromDetail()
    refreshList()
    return
  }

  const signature = buildQuerySignature(route.query)
  if (signature === lastQuerySignature.value) {
    if (shouldRestoreFromDetail()) {
      savedScrollTop.value = readSavedScroll()
      if (list.value.length > 0) {
        restoreListScroll()
      } else if (savedScrollTop.value > 0) {
        needRestoreAfterLoad.value = true
      }
      clearRestoreFromDetail()
    }
    // 如果列表为空且未加载完成，触发数据加载
    if (list.value.length === 0 && !finished.value) {
      onLoad()
    }
    return
  }
  lastQuerySignature.value = signature
  syncFilterFromRouteQuery(route.query)
  loadAreaOptions()
  savedScrollTop.value = 0
  sessionStorage.removeItem(HOUSE_LIST_SCROLL_KEY)
  clearRestoreFromDetail()
  refreshList()
})

onBeforeRouteLeave((to) => {
  if (to.name === 'HouseDetail') {
    saveListScroll()
    markRestoreFromDetail()
    return
  }
  clearRestoreFromDetail()
  sessionStorage.removeItem(HOUSE_LIST_SCROLL_KEY)
})
</script>

<style lang="scss" scoped>
// 使用全局变量
$primary: $primary-color;
$bg-color: $background-color;
$filterHeight: 48px;

.house-list-page {
  min-height: 100vh;
  background: $bg-color;
  padding-bottom: env(safe-area-inset-bottom);
}

.city-selector {
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 4px 8px;
  font-size: 13px;
  color: #333;

  .city-name {
    max-width: 60px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.empty-tip {
  color: #969799;
  font-size: 13px;
  margin-bottom: 12px;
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
      justify-content: space-between;
      margin-top: 8px;
      
      .price {
        color: #ff525d;
        font-weight: 600;
        
        .currency { font-size: 12px; margin-right: 1px; }
        .num { font-size: 16px; }
        .unit { font-size: 12px; color: #969799; font-weight: normal; margin-left: 1px; }
      }

      .meta-info {
        display: flex;
        gap: 12px;
        
        .meta-item {
          display: flex;
          align-items: center;
          font-size: 12px;
          color: #969799;
          
          .van-icon {
            margin-right: 4px;
            font-size: 14px;
          }
        }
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
