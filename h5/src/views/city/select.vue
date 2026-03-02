<template>
  <div class="city-page">
    <van-nav-bar
      title="选择城市"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <div class="search-bar">
      <van-search
        v-model.trim="keyword"
        shape="round"
        placeholder="搜索城市名称"
        @update:model-value="onSearchChange"
        @clear="clearSearch"
      />
    </div>

    <div v-if="keyword" class="search-result">
      <template v-if="tips.length > 0">
        <div
          v-for="tip in tips"
          :key="tipKey(tip)"
          class="result-item"
          @click="selectTip(tip)"
        >
          <van-icon name="location-o" class="result-icon" />
          <div class="result-info">
            <span class="result-name">{{ tip.name }}</span>
            <span class="result-sub">{{ formatTipSubtitle(tip) }}</span>
          </div>
        </div>
      </template>
      <div v-else-if="searching" class="result-empty">
        <van-loading size="18" />
        <span style="margin-top: 8px;">搜索中...</span>
      </div>
      <div v-else class="result-empty">
        <van-icon name="search" size="32" color="#ccc" />
        <span style="margin-top: 8px;">未找到"{{ keyword }}"相关城市</span>
      </div>
    </div>

    <div v-show="!keyword" class="main-content">
      <van-index-bar :index-list="indexList" :sticky-offset-top="100" highlight-color="#00ae66">
        
        <van-index-anchor index="#">当前/最近</van-index-anchor>
        <div class="custom-section">
          <div class="section-header">定位城市</div>
          <div class="location-row">
            <div class="location-city" @click="useCurrentCity">
              <van-icon name="location" class="locate-icon" />
              <span>{{ currentCityText }}</span>
            </div>
            <span class="relocate-text" @click="relocate">{{ locating ? '定位中...' : '重新定位' }}</span>
          </div>

          <template v-if="recentCities.length">
            <div class="section-header" style="margin-top: 16px;">最近访问</div>
            <div class="city-chips">
              <div
                v-for="city in recentCities"
                :key="city.adcode"
                class="city-chip"
                @click="selectCity(city)"
              >
                {{ city.name }}
              </div>
            </div>
          </template>
        </div>

        <van-index-anchor index="热">热门城市</van-index-anchor>
        <div class="custom-section">
          <div class="city-chips">
            <div
              v-for="city in hotCities"
              :key="city.adcode"
              class="city-chip hot"
              @click="selectCity(city)"
            >
              {{ city.name }}
            </div>
          </div>
        </div>

        <template v-for="group in groupedCities" :key="group.letter">
          <van-index-anchor :index="group.letter" />
          <van-cell
            v-for="city in group.cities"
            :key="city.adcode"
            :title="city.name"
            clickable
            @click="selectCity(city)"
          />
        </template>

      </van-index-bar>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getDistrictTree, getMapTips, getMapRegeo } from '@/api/map'
import { useCityStore } from '@/stores/city'

const router = useRouter()
const cityStore = useCityStore()

const RECENT_CITY_KEY = 'h5_recent_cities_v1'
const keyword = ref('')
const tips = ref([])
const searching = ref(false)
const searchTimer = ref(null)
const allCities = ref([])
const locating = ref(false)

const hotCities = [
  { name: '北京', adcode: '110000' }, { name: '上海', adcode: '310000' },
  { name: '广州', adcode: '440100' }, { name: '深圳', adcode: '440300' },
  { name: '杭州', adcode: '330100' }, { name: '成都', adcode: '510100' },
  { name: '武汉', adcode: '420100' }, { name: '西安', adcode: '610100' },
  { name: '南京', adcode: '320100' }, { name: '重庆', adcode: '500000' },
  { name: '苏州', adcode: '320500' }, { name: '天津', adcode: '120000' }
]

const cleanText = (value) => {
  if (value == null) return ''
  const text = String(value).trim()
  return (!text || text === '[]' || text === '{}' || text === 'null') ? '' : text
}

// ----------------- 最近访问城市逻辑 -----------------
const loadRecentCities = () => {
  try {
    const raw = localStorage.getItem(RECENT_CITY_KEY)
    if (!raw) return []
    const data = JSON.parse(raw)
    return Array.isArray(data) ? data.filter(item => cleanText(item?.name) && cleanText(item?.adcode)) : []
  } catch {
    return []
  }
}

const recentCities = ref(loadRecentCities())

const saveRecentCity = (city) => {
  const name = cleanText(city?.name)
  const adcode = cleanText(city?.adcode)
  if (!name || !adcode) return
  const next = [{ name, adcode }, ...recentCities.value.filter(item => item.adcode !== adcode)].slice(0, 8)
  recentCities.value = next
  localStorage.setItem(RECENT_CITY_KEY, JSON.stringify(next))
}

const currentCityText = computed(() => cityStore.displayName || cityStore.selection?.cityName || cityStore.currentCity || '北京')

// ----------------- 拼音与分组逻辑 -----------------
// 补丁：处理国内著名多音字城市，防止“重庆”跑到 Z，“厦门”跑到 S
const polyphoneMap = {
  '重庆': 'C', '长沙': 'C', '长春': 'C', '长治': 'C', '厦门': 'X'
}

const cityInitial = (name) => {
  const text = cleanText(name)
  if (!text) return '#'
  
  // 1. 优先查多音字补丁表
  for (const [key, letter] of Object.entries(polyphoneMap)) {
    if (text.startsWith(key)) return letter
  }

  // 2. 常规英文或拼音提取
  const first = text.charAt(0)
  if (/^[A-Za-z]$/.test(first)) return first.toUpperCase()
  const letters = 'ABCDEFGHJKLMNOPQRSTWXYZ'
  const boundaries = ['阿', '芭', '擦', '搭', '蛾', '发', '噶', '哈', '击', '喀', '垃', '妈', '拿', '哦', '啪', '期', '然', '撒', '塌', '挖', '昔', '压', '匝']
  for (let i = boundaries.length - 1; i >= 0; i -= 1) {
    if (first.localeCompare(boundaries[i], 'zh-CN') >= 0) return letters[i] || '#'
  }
  return '#'
}

const groupedCities = computed(() => {
  const map = new Map()
  allCities.value.forEach((city) => {
    const letter = cityInitial(city.name)
    if (!map.has(letter)) map.set(letter, [])
    map.get(letter).push(city)
  })
  
  return Array.from(map.entries())
    .sort((a, b) => {
      if (a[0] === '#') return 1
      if (b[0] === '#') return -1
      return a[0].localeCompare(b[0])
    })
    .map(([letter, cities]) => ({
      letter,
      cities: cities.sort((x, y) => x.name.localeCompare(y.name, 'zh-CN'))
    }))
})

// 构造 Vant 侧边栏的索引字典: #, 热, A, B, C...
const indexList = computed(() => {
  const azList = groupedCities.value.map(item => item.letter)
  return ['#', '热', ...azList]
})

// ----------------- 基础数据加载 -----------------
const loadAllCities = async () => {
  try {
    const res = await getDistrictTree({ keywords: '中国', subdistrict: 2 })
    const provinces = Array.isArray(res.data?.children) ? res.data.children : []
    const cityMap = new Map()
    provinces.forEach((province) => {
      const cityChildren = Array.isArray(province.children) ? province.children : []
      if (cityChildren.length > 0) {
        cityChildren.forEach((city) => {
          const cityName = cleanText(city.name)
          const cityAdcode = cleanText(city.adcode)
          if (cityName && cityAdcode) cityMap.set(cityAdcode, { name: cityName, adcode: cityAdcode })
        })
      } else {
        const n = cleanText(province.name)
        const a = cleanText(province.adcode)
        if (n && a) cityMap.set(a, { name: n, adcode: a })
      }
    })
    allCities.value = Array.from(cityMap.values())
  } catch {
    allCities.value = hotCities.slice()
    showToast('加载城市列表失败')
  }
}

// ----------------- 交互事件 -----------------
const selectCity = (city) => {
  const cityName = cleanText(city.name)
  const cityAdcode = cleanText(city.adcode)
  if (!cityName) return
  cityStore.setSelection({
    cityName,
    cityAdcode,
    districtName: '',
    districtAdcode: '',
    poiName: '',
    source: 'manual',
    locSource: 'manual',
  })
  saveRecentCity({ name: cityName, adcode: cityAdcode })
  router.back()
}

const useCurrentCity = () => {
  const cityName = cleanText(cityStore.selection?.cityName) || cityStore.currentCity || '北京'
  selectCity({ name: cityName, adcode: cleanText(cityStore.selection?.cityAdcode) || '110000' })
}

const getCurrentPosition = () => {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error('当前设备不支持定位'))
      return
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve(pos),
      (err) => reject(err),
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 }
    )
  })
}

const relocate = async () => {
  if (locating.value) return
  locating.value = true
  cityStore.setSelection({ locating: true })
  try {
    const pos = await getCurrentPosition()
    const lng = Number(pos.coords.longitude)
    const lat = Number(pos.coords.latitude)
    const regeo = await getMapRegeo({ lng, lat })
    const data = regeo.data || {}
    const cityName = cleanText(data.city) || cleanText(data.district) || cityStore.currentCity || '北京'
    const districtName = cleanText(data.district)
    const adcode = cleanText(data.adcode)
    const cityAdcode = adcode.length >= 4 ? `${adcode.slice(0, 4)}00` : (cityStore.selection?.cityAdcode || '110000')
    cityStore.setSelection({
      cityName,
      cityAdcode,
      districtName,
      districtAdcode: adcode,
      poiName: cleanText(data.poiName),
      centerLng: Number.isFinite(lng) ? lng : null,
      centerLat: Number.isFinite(lat) ? lat : null,
      source: 'gps',
      locSource: 'gps',
      locating: false,
    })
    saveRecentCity({ name: cityName, adcode: cityAdcode })
    showToast('定位成功')
  } catch (error) {
    cityStore.setSelection({ locating: false })
    showToast('定位失败，请检查定位权限')
  } finally {
    locating.value = false
  }
}

const onSearch = async () => {
  if (!keyword.value) { tips.value = []; return }
  searching.value = true
  try {
    const res = await getMapTips({ keywords: keyword.value, cityLimit: false })
    tips.value = Array.isArray(res.data) ? res.data : []
  } catch {
    showToast('搜索失败，请稍后再试')
  } finally {
    searching.value = false
  }
}

const onSearchChange = () => {
  clearTimeout(searchTimer.value)
  if (!keyword.value) { tips.value = []; return }
  searching.value = true
  searchTimer.value = setTimeout(onSearch, 300)
}

const clearSearch = () => {
  keyword.value = ''
  tips.value = []
}

const tipKey = (tip) => `${tip.name || ''}-${tip.adcode || ''}-${tip.lng || ''}`

const formatTipSubtitle = (tip) => {
  return [cleanText(tip.city), cleanText(tip.district), cleanText(tip.address)].filter(Boolean).join(' · ') || '暂无详细地址'
}

const selectTip = (tip) => {
  const tipAdcode = cleanText(tip.adcode)
  const guessedCityAdcode = tipAdcode.length >= 4 ? `${tipAdcode.slice(0, 4)}00` : ''
  const cityName = cleanText(tip.city) || allCities.value.find((item) => item.adcode === guessedCityAdcode)?.name || currentCityText.value
  const poiName = cleanText(tip.name)
  // district 只保留最后一级名称，避免完整地址匹配失败
  const districtName = extractLastDistrict(cleanText(tip.district))
  cityStore.setSelection({
    cityName,
    cityAdcode: guessedCityAdcode || cityStore.selection?.cityAdcode,
    districtName,
    districtAdcode: tipAdcode,
    poiName,
    centerLng: tip.lng ?? null,
    centerLat: tip.lat ?? null,
    source: 'search',
    locSource: 'search',
  })
  saveRecentCity({ name: cityName, adcode: guessedCityAdcode || '110000' })
  router.back()
}

/**
 * 从完整行政区划中提取最后一级名称
 * 例如: "云南省曲靖市宣威市" -> "宣威市"
 */
const extractLastDistrict = (fullDistrict) => {
  if (!fullDistrict || typeof fullDistrict !== 'string') return ''
  const parts = fullDistrict.split(/[省市区县]/).filter(Boolean)
  if (parts.length === 0) return fullDistrict.trim()
  const lastPart = parts[parts.length - 1].trim()
  if (fullDistrict.endsWith('市')) return lastPart + '市'
  if (fullDistrict.endsWith('区')) return lastPart + '区'
  if (fullDistrict.endsWith('县')) return lastPart + '县'
  return lastPart
}

onMounted(loadAllCities)
</script>

<style scoped lang="scss">
$brand: #00ae66;
$brand-light: rgba(0, 174, 102, 0.08);
$text-primary: #1a1a1a;
$text-secondary: #666;
$text-placeholder: #bbb;
$bg-page: #f4f5f7;
$bg-card: #fff;
$border: #efefef;

.city-page {
  min-height: 100vh;
  background: $bg-page;
}

/* 搜索栏吸顶 */
.search-bar {
  position: sticky;
  top: 46px; /* van-nav-bar 高度 */
  z-index: 50;
  background: #fff;
}

/* 搜索结果覆盖层 */
.search-result {
  position: fixed;
  top: 100px; /* nav + search 的高度 */
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 40;
  background: $bg-card;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
}

.result-item {
  display: flex;
  align-items: center;
  padding: 13px 16px;
  border-bottom: 1px solid $border;
  gap: 10px;
  transition: background 0.15s;

  &:active { background: #f9f9f9; }
}

.result-icon {
  color: $brand;
  font-size: 18px;
}

.result-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.result-name {
  font-size: 14px;
  color: $text-primary;
}

.result-sub {
  font-size: 12px;
  color: $text-secondary;
}

.result-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 80px 0;
  color: $text-placeholder;
  font-size: 13px;
}

/* 主内容区 & 自定义面板 */
.main-content {
  padding-bottom: 20px;
}

.custom-section {
  padding: 12px 16px 20px;
  background: #fff;
}

.section-header {
  font-size: 13px;
  font-weight: 600;
  color: $text-secondary;
  margin-bottom: 12px;
}

.location-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.location-city {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 16px;
  font-weight: 600;
  color: $brand;
  cursor: pointer;
}

.locate-icon {
  font-size: 18px;
}

.relocate-text {
  font-size: 12px;
  color: $text-secondary;
  border: 1px solid $border;
  border-radius: 12px;
  padding: 3px 10px;
  cursor: pointer;
  
  &:active { background: #f9f9f9; }
}

/* 网格卡片 */
.city-chips {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.city-chip {
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  background: #f7f8fa;
  font-size: 13px;
  color: $text-primary;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;

  &:active { 
    background: $brand-light; 
    color: $brand; 
  }
}

// 覆盖 Vant index-bar 锚点样式
:deep(.van-index-anchor) {
  color: $text-secondary;
  font-weight: 600;
  background: #f7f8fa;
}
</style>
