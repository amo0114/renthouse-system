<template>
  <div class="house-list-page">
    <!-- Sticky Header Group -->
    <div
      ref="headerWrapperRef"
      class="sticky-header-container"
      :class="{ 'header--hidden': !showHeader && !isDropdownOpen }"
    >
      <!-- Layer 1: Primary Header Row (True Level 1 Search Architecture) -->
      <div class="primary-header-row">
        <button type="button" class="city-selector" @click="goSelectCity">
          <span class="city-name">{{ currentCityName }}</span>
          <van-icon name="arrow-down" class="sys-icon-micro sys-ml-1" />
        </button>
        <button type="button" class="ios-search-bar" @click="showSearchPopup = true">
          <van-icon name="search" class="sys-icon-tertiary" />
          <span class="ios-search-text" :class="{ 'has-keyword': filterValues.keyword }">
            {{ filterValues.keyword || '搜索小区、商圈或地铁站' }}
          </span>
        </button>
      </div>

      <!-- Layer 2: Filter Bar (System Segment Control Style) -->
      <div class="filter-bar-wrapper">
        <van-dropdown-menu class="sys-filter-menu" ref="dropdownRef" :swipe-threshold="0">
          <van-dropdown-item
            v-model="filterValues.area"
            :options="areaOptions"
            @change="onFilterChange"
            @open="isDropdownOpen = true"
            @close="isDropdownOpen = false"
            teleport="body"
            class="sys-dropdown-item"
          />
          <van-dropdown-item
            v-model="filterValues.priceKey"
            :options="priceOptions"
            @change="onFilterChange"
            @open="isDropdownOpen = true"
            @close="isDropdownOpen = false"
            teleport="body"
            class="sys-dropdown-item"
          />
          <van-dropdown-item
            v-model="filterValues.rentType"
            :options="rentTypeOptions"
            @change="onFilterChange"
            @open="isDropdownOpen = true"
            @close="isDropdownOpen = false"
            teleport="body"
            class="sys-dropdown-item"
          />
          <van-dropdown-item
            :title="activeMoreFilterCount > 0 ? `更多(${activeMoreFilterCount})` : '更多'"
            ref="moreFilterRef"
            teleport="body"
            @open="isDropdownOpen = true"
            @close="isDropdownOpen = false"
            :class="{ 'has-active-filters': activeMoreFilterCount > 0 }"
          >
            <div class="more-filter-panel">
              <div class="filter-group">
                <div class="group-title">户型</div>
                <div class="group-options">
                  <button
                    v-for="opt in typeOptions.slice(1)"
                    :key="opt.value"
                    type="button"
                    class="opt-btn"
                    :class="{ active: tempMoreFilter.roomType === opt.value }"
                    @click="tempMoreFilter.roomType = opt.value"
                  >
                    {{ opt.text }}
                  </button>
                </div>
              </div>

              <div class="filter-group">
                <div class="group-title">朝向</div>
                <div class="group-options">
                  <button
                    v-for="opt in orientationOptions"
                    :key="opt.value"
                    type="button"
                    class="opt-btn"
                    :class="{ active: tempMoreFilter.orientation === opt.value }"
                    @click="tempMoreFilter.orientation = opt.value"
                  >
                    {{ opt.text }}
                  </button>
                </div>
              </div>

              <div class="filter-group">
                <div class="group-title">装修</div>
                <div class="group-options">
                  <button
                    v-for="opt in decorationOptions"
                    :key="opt.value"
                    type="button"
                    class="opt-btn"
                    :class="{ active: tempMoreFilter.decoration === opt.value }"
                    @click="tempMoreFilter.decoration = opt.value"
                  >
                    {{ opt.text }}
                  </button>
                </div>
              </div>

              <div class="filter-group">
                <div class="group-title">付款方式</div>
                <div class="group-options">
                  <button
                    v-for="opt in payMethodOptions"
                    :key="opt.value"
                    type="button"
                    class="opt-btn"
                    :class="{ active: tempMoreFilter.payMethod === opt.value }"
                    @click="tempMoreFilter.payMethod = opt.value"
                  >
                    {{ opt.text }}
                  </button>
                </div>
              </div>

              <div class="filter-group">
                <div class="group-title">特色</div>
                <div class="group-options">
                  <button
                    v-for="opt in featureOptions"
                    :key="opt.value"
                    type="button"
                    class="opt-btn"
                    :class="{ active: tempMoreFilter.features.includes(opt.value) }"
                    @click="toggleFeature(opt.value)"
                  >
                    {{ opt.text }}
                  </button>
                </div>
              </div>

              <div class="filter-footer">
                <button type="button" class="action-btn btn-reset" @click="resetMoreFilter">重置</button>
                <button type="button" class="action-btn btn-confirm" @click="confirmMoreFilter">确定</button>
              </div>
            </div>
          </van-dropdown-item>
        </van-dropdown-menu>
      </div>

      <!-- Layer 3: Selected Condition Chips (iOS Capsule Style) -->
      <div class="active-filter-row" v-if="selectedFilterChips.length > 0">
        <div class="chips-scroll">
          <button
            v-for="chip in selectedFilterChips"
            :key="chip.key + '-' + chip.value"
            type="button"
            class="ios-chip"
            @click="removeFilterChip(chip)"
          >
            {{ chip.label }}
            <van-icon name="cross" />
          </button>
        </div>
        <button type="button" class="ios-btn-text sys-ml-3" @click="clearAllFilter">
          清空
        </button>
      </div>
    </div>

    <!-- Dynamic Header Placeholder -->
    <div class="header-placeholder" :style="{ height: headerHeight + 'px' }"></div>

    <!-- List Section -->
    <van-pull-refresh v-model="refreshing" @refresh="onRefresh" class="house-list-refresh">
      <!-- Minimalist Result Summary -->
      <div class="list-result-count" v-if="!loading && list.length > 0">
        共找到 {{ list.length }} 套房源
      </div>

      <van-list
        :loading="loading"
        :finished="finished"
        :immediate-check="true"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div
          class="ios-list-item"
          v-for="house in list"
          :key="house.id"
          v-memo="[house.id, house.rent, house.collectCount, house.viewCount, house.distance]"
          @click="goDetail(house.id)"
        >
          <div class="item-media">
            <van-image :src="house.coverUrl" fit="cover" lazy-load class="media-img">
              <template #loading>
                <van-loading type="spinner" class="sys-loading-icon" />
              </template>
            </van-image>
            <div class="media-tag" v-if="house.rentType">
              {{ house.rentType === '1' || house.rentType === 1 ? '整租' : '合租' }}
            </div>
          </div>

          <div class="item-body">
            <div class="item-title">{{ house.title }}</div>

            <div class="item-subtitle">
              {{ house.roomNum }}室{{ house.hallNum }}厅
              <span class="divider">·</span>
              {{ house.area }}㎡
              <span class="divider" v-if="formatFloor(house)">·</span>
              {{ formatFloor(house) }}
            </div>

            <div class="item-subtitle">
              {{ house.district || house.address || currentCityName }}
              <span v-if="house.distance != null" class="sys-ml-1">
                <span class="divider">·</span>
                距您 {{ formatDistance(house.distance) }}
              </span>
            </div>

            <div class="item-tags" v-if="house.tags && house.tags.length > 0">
              <!-- Semantic Hierarchy for Tags -->
              <span
                class="sys-tag"
                :class="{ 'sys-tag-primary': index === 0 }"
                v-for="(tag, index) in house.tags.slice(0, 3)"
                :key="tag"
              >
                {{ tag }}
              </span>
            </div>

            <div class="item-price">
              {{ house.rent }}<span class="unit">元/月</span>
            </div>
          </div>
        </div>

        <div v-if="loading && list.length > 0" class="loading-more-status">
          <van-loading class="sys-loading-icon" vertical>加载中...</van-loading>
        </div>

        <van-empty
          v-if="!loading && list.length === 0"
          description="暂无符合条件的房源"
          image="search"
        >
          <div class="empty-actions">
            <button type="button" class="ios-btn-secondary" @click="clearAllFilter">
              清空筛选
            </button>
            <button type="button" class="ios-btn-secondary sys-ml-3" @click="goSelectCity">
              切换城市
            </button>
          </div>
        </van-empty>
      </van-list>
    </van-pull-refresh>

    <!-- Fullscreen Search Modal (Pure System Experience) -->
    <van-popup
      v-model:show="showSearchPopup"
      position="right"
      class="sys-fullscreen-modal"
      teleport="body"
    >
      <div class="search-modal-container">
        <!-- Unified Top Header for Search -->
        <div class="search-modal-header">
          <button type="button" class="sys-btn-icon" @click="showSearchPopup = false">
            <van-icon name="arrow-left" size="20" />
          </button>
          <div class="ios-search-input-wrap">
            <van-icon name="search" class="sys-icon-tertiary" />
            <input
              type="text"
              v-model="searchDraft"
              class="ios-search-input"
              placeholder="搜索小区、商圈或地铁站"
              @keyup.enter="submitSearch"
              v-focus
            />
            <button
              type="button"
              class="sys-btn-clear"
              v-show="searchDraft"
              @click="clearSearch"
            >
              <van-icon name="clear" />
            </button>
          </div>
          <button
            type="button"
            class="ios-btn-text sys-ml-1"
            :disabled="!searchDraft.trim()"
            @click="submitSearch"
          >
            搜索
          </button>
        </div>

        <!-- System Grouped Lists for History/Hot -->
        <div class="search-modal-body">
          <div class="sys-list-group" v-if="searchHistory.length > 0">
            <div class="sys-list-header">
              <span>历史搜索</span>
              <button type="button" class="ios-btn-text" @click="clearSearchHistory">清空</button>
            </div>
            <div class="sys-list-content">
              <button
                type="button"
                class="sys-list-item"
                v-for="(item, index) in searchHistory"
                :key="index"
                @click="applyHistorySearch(item)"
              >
                <van-icon name="clock-o" class="sys-icon-tertiary item-icon" />
                <span class="item-text">{{ item }}</span>
              </button>
            </div>
          </div>

          <div class="sys-list-group">
            <div class="sys-list-header">
              <span>热门位置</span>
            </div>
            <div class="sys-list-content">
              <button
                type="button"
                class="sys-list-item"
                v-for="(item, index) in hotSearchTags"
                :key="index"
                @click="applyHotSearch(item)"
              >
                <van-icon name="fire-o" class="sys-icon-tertiary item-icon" />
                <span class="item-text">{{ item.label }}</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </van-popup>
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

const vFocus = {
  mounted: (el) => {
    // Focus when search modal opens
    setTimeout(() => {
      el.focus()
    }, 100)
  }
}

const router = useRouter()
const route = useRoute()
const cityStore = useCityStore()
const { fetchHouseList, fetchDictOptions } = useHouseList()
const moreFilterRef = ref(null)
const dropdownRef = ref(null)
const headerWrapperRef = ref(null)
const headerHeight = ref(98) // Fallback height (54 + 44)
let resizeObserver = null

// ========== Scroll & Visibility State ==========
const showHeader = ref(true)
const lastScrollTop = ref(0)
const scrollThreshold = 10
const isDropdownOpen = ref(false)

const onScroll = () => {
  if (isDropdownOpen.value) return

  const scrollTop = window.pageYOffset || document.documentElement.scrollTop
  const delta = scrollTop - lastScrollTop.value

  if (Math.abs(delta) < scrollThreshold) return

  if (delta > 0 && scrollTop > 100) {
    showHeader.value = false
  } else if (delta < 0 || scrollTop <= 50) {
    showHeader.value = true
  }

  lastScrollTop.value = scrollTop
}

// ========== 搜索弹层状态 ==========
const showSearchPopup = ref(false)
const searchHistory = ref([])
// Mental Model: Only locations
const hotSearchTags = ref([
  { label: 'CBD', value: 'CBD', type: 'keyword' },
  { label: '高新区', value: '高新区', type: 'keyword' },
  { label: '一号线', value: '一号线', type: 'keyword' },
  { label: '软件园', value: '软件园', type: 'keyword' }
])

// ========== 数据与状态 ==========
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
const SEARCH_HISTORY_KEY = 'h5_house_list_search_history'
const searchDraft = ref('')

const filterValues = reactive({
  city: '',
  cityAdcode: '',
  keyword: '',
  area: '',
  areaName: '',
  priceKey: '',
  roomType: '',
  rentType: '',
  orientation: '',
  decoration: '',
  payMethod: '',
  features: [],
})

const tempMoreFilter = reactive({
  roomType: '',
  orientation: '',
  decoration: '',
  payMethod: '',
  features: [],
})

const activeMoreFilterCount = computed(() => {
  let count = 0
  if (filterValues.roomType) count++
  if (filterValues.orientation) count++
  if (filterValues.decoration) count++
  if (filterValues.payMethod) count++
  if (filterValues.features && filterValues.features.length > 0) count++
  return count
})

// ========== 选项数据配置 ==========
const areaOptions = ref([{ text: '区域', value: '' }])

const priceOptions = [
  { text: '租金', value: '' },
  { text: '1500以下', value: 'p1' },
  { text: '1500-3000', value: 'p2' },
  { text: '3000-5000', value: 'p3' },
  { text: '5000-8000', value: 'p4' },
  { text: '8000以上', value: 'p5' },
]

const rentTypeOptions = [
  { text: '租型', value: '' },
  { text: '整租', value: '1' },
  { text: '合租', value: '2' },
]

const typeOptions = [
  { text: '不限', value: '' },
  { text: '一室', value: '1室' },
  { text: '二室', value: '2室' },
  { text: '三室', value: '3室' },
  { text: '四室及以上', value: '4室+' },
]

const orientationOptions = ref([{ text: '不限', value: '' }])
const decorationOptions = ref([])
const payMethodOptions = ref([])
const featureOptions = ref([])

const priceRangeMap = {
  p1: { min: 0, max: 1500 },
  p2: { min: 1500, max: 3000 },
  p3: { min: 3000, max: 5000 },
  p4: { min: 5000, max: 8000 },
  p5: { min: 8000, max: null },
}

const priceRange = computed(() => priceRangeMap[filterValues.priceKey] || null)
const selectedCity = computed(() => filterValues.city || cityStore.currentCity)
const currentCityName = computed(() => cityStore.displayName || cityStore.currentCity)

const formatPayMethodLabel = (value) => {
  if (!value) return ''
  const matchedOption = payMethodOptions.value.find((item) => item.value === value || item.text === value)
  if (matchedOption?.text) {
    return matchedOption.text
  }
  const match = String(value).trim().match(/^y(\d+)f(\d+)$/i)
  if (match) {
    return `押${match[1]}付${match[2]}`
  }
  return String(value)
}

const selectedFilterChips = computed(() => {
  const chips = []
  if (filterValues.keyword) {
    chips.push({ key: 'keyword', value: filterValues.keyword, label: filterValues.keyword })
  }
  if (filterValues.areaName) {
    chips.push({ key: 'area', value: filterValues.areaName, label: filterValues.areaName })
  }
  if (filterValues.priceKey) {
    const option = priceOptions.find((item) => item.value === filterValues.priceKey)
    if (option?.text) {
      chips.push({ key: 'priceKey', value: filterValues.priceKey, label: option.text })
    }
  }
  if (filterValues.rentType) {
    const label = rentTypeOptions.find((item) => item.value === filterValues.rentType)?.text
    chips.push({ key: 'rentType', value: filterValues.rentType, label: label || filterValues.rentType })
  }
  if (filterValues.roomType) {
    const option = typeOptions.find((item) => item.value === filterValues.roomType)
    chips.push({ key: 'roomType', value: filterValues.roomType, label: option?.text || filterValues.roomType })
  }
  if (filterValues.orientation) {
    const option = orientationOptions.value.find((item) => item.value === filterValues.orientation)
    chips.push({ key: 'orientation', value: filterValues.orientation, label: option?.text || filterValues.orientation })
  }
  if (filterValues.decoration) {
    const option = decorationOptions.value.find((item) => item.value === filterValues.decoration)
    chips.push({ key: 'decoration', value: filterValues.decoration, label: option?.text || filterValues.decoration })
  }
  if (filterValues.payMethod) {
    chips.push({ key: 'payMethod', value: filterValues.payMethod, label: formatPayMethodLabel(filterValues.payMethod) })
  }
  filterValues.features.forEach((feature) => {
    const option = featureOptions.value.find((item) => item.value === feature)
    chips.push({ key: 'feature', value: feature, label: option?.text || feature })
  })
  return chips
})

const goSelectCity = () => router.push('/city/select')

// ========== 搜索相关方法 ==========
const loadSearchHistory = () => {
  try {
    const raw = localStorage.getItem(SEARCH_HISTORY_KEY)
    if (raw) {
      searchHistory.value = JSON.parse(raw).slice(0, 8)
    }
  } catch {
    searchHistory.value = []
  }
}

const saveSearchHistory = (keyword) => {
  if (!keyword || !keyword.trim()) return
  const trimmed = keyword.trim()
  const newHistory = [trimmed, ...searchHistory.value.filter((item) => item !== trimmed)].slice(0, 8)
  searchHistory.value = newHistory
  localStorage.setItem(SEARCH_HISTORY_KEY, JSON.stringify(newHistory))
}

const clearSearchHistory = () => {
  searchHistory.value = []
  localStorage.removeItem(SEARCH_HISTORY_KEY)
}

const submitSearch = () => {
  const keyword = searchDraft.value.trim()
  filterValues.keyword = keyword
  if (keyword) {
    saveSearchHistory(keyword)
  }
  showSearchPopup.value = false
  refreshList()
}

const clearSearch = () => {
  searchDraft.value = ''
  filterValues.keyword = ''
}

const applyHistorySearch = (keyword) => {
  searchDraft.value = keyword
  filterValues.keyword = keyword
  showSearchPopup.value = false
  refreshList()
}

const applyHotSearch = (item) => {
  if (item.type === 'keyword') {
    searchDraft.value = item.value
    filterValues.keyword = item.value
  }
  showSearchPopup.value = false
  refreshList()
}

// ========== 字典加载 ==========
const loadDicts = async () => {
  try {
    const orientationList = await fetchDictOptions('orientation')
    orientationOptions.value = [{ text: '不限', value: '' }, ...orientationList]
    decorationOptions.value = await fetchDictOptions('decoration')
    payMethodOptions.value = await fetchDictOptions('pay_method')
    featureOptions.value = await fetchDictOptions('facility')
  } catch (error) {
    console.error('字典加载失败', error)
  }
}

const looksLikeAdcode = (value) => typeof value === 'string' && /^\d{6,}$/.test(value.trim())

const parseChineseNumber = (value) => {
  const text = String(value || '').trim()
  if (!text) return NaN
  if (/^\d+$/.test(text)) return Number(text)

  const map = { 零: 0, 一: 1, 二: 2, 两: 2, 三: 3, 四: 4, 五: 5, 六: 6, 七: 7, 八: 8, 九: 9, 十: 10 }
  if (text === '十') return 10
  if (text.length === 2 && text[0] === '十' && map[text[1]] != null) return 10 + map[text[1]]
  if (text.length === 2 && map[text[0]] != null && text[1] === '十') return map[text[0]] * 10
  if (text.length === 3 && map[text[0]] != null && text[1] === '十' && map[text[2]] != null) {
    return map[text[0]] * 10 + map[text[2]]
  }
  if (map[text] != null) return map[text]
  return NaN
}

const normalizePayMethodValue = (value) => {
  const raw = typeof value === 'string' ? value.trim() : ''
  if (!raw) return ''
  if (/^y\d+f\d+$/i.test(raw)) return raw.toLowerCase()

  const matchedOption = payMethodOptions.value.find((item) => item.value === raw || item.text === raw)
  if (matchedOption?.value) {
    return matchedOption.value
  }

  const match = raw.replace(/\s+/g, '').match(/^押([一二三四五六七八九十两\d]+)付([一二三四五六七八九十两\d]+)$/)
  if (!match) {
    return raw
  }

  const deposit = parseChineseNumber(match[1])
  const pay = parseChineseNumber(match[2])
  if (Number.isNaN(deposit) || Number.isNaN(pay)) {
    return raw
  }
  return `y${deposit}f${pay}`
}

const syncAreaFromOptions = () => {
  if (filterValues.area) {
    const selectedOption = areaOptions.value.find(opt => opt.value === filterValues.area)
    if (selectedOption) {
      filterValues.areaName = selectedOption.name || selectedOption.text || filterValues.areaName
    }
    return
  }

  if (!filterValues.areaName) return

  const matchedOption = areaOptions.value.find(opt => {
    const optionName = opt.name || opt.text || ''
    return optionName === filterValues.areaName || extractLastDistrict(optionName) === extractLastDistrict(filterValues.areaName)
  })

  if (matchedOption?.value) {
    filterValues.area = matchedOption.value
    filterValues.areaName = matchedOption.name || matchedOption.text || filterValues.areaName
  }
}

// ========== 业务逻辑方法 ==========
const onFilterChange = () => {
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
  tempMoreFilter.roomType = ''
  tempMoreFilter.orientation = ''
  tempMoreFilter.decoration = ''
  tempMoreFilter.payMethod = ''
  tempMoreFilter.features = []
}

const confirmMoreFilter = () => {
  filterValues.roomType = tempMoreFilter.roomType
  filterValues.orientation = tempMoreFilter.orientation
  filterValues.decoration = tempMoreFilter.decoration
  filterValues.payMethod = tempMoreFilter.payMethod
  filterValues.features = [...tempMoreFilter.features]
  moreFilterRef.value?.toggle()
  refreshList()
}

const removeFilterChip = (chip) => {
  switch (chip.key) {
    case 'keyword':
      filterValues.keyword = ''
      searchDraft.value = ''
      break
    case 'area':
      filterValues.area = ''
      filterValues.areaName = ''
      break
    case 'priceKey':
      filterValues.priceKey = ''
      break
    case 'roomType':
      filterValues.roomType = ''
      tempMoreFilter.roomType = ''
      break
    case 'rentType':
      filterValues.rentType = ''
      break
    case 'orientation':
      filterValues.orientation = ''
      tempMoreFilter.orientation = ''
      break
    case 'decoration':
      filterValues.decoration = ''
      tempMoreFilter.decoration = ''
      break
    case 'payMethod':
      filterValues.payMethod = ''
      tempMoreFilter.payMethod = ''
      break
    case 'feature':
      filterValues.features = filterValues.features.filter((item) => item !== chip.value)
      tempMoreFilter.features = tempMoreFilter.features.filter((item) => item !== chip.value)
      break
  }
  refreshList()
}

const clearAllFilter = () => {
  filterValues.keyword = ''
  filterValues.area = ''
  filterValues.areaName = ''
  filterValues.priceKey = ''
  filterValues.roomType = ''
  filterValues.rentType = ''
  filterValues.orientation = ''
  filterValues.decoration = ''
  filterValues.payMethod = ''
  filterValues.features = []

  tempMoreFilter.roomType = ''
  tempMoreFilter.orientation = ''
  tempMoreFilter.decoration = ''
  tempMoreFilter.payMethod = ''
  tempMoreFilter.features = []
  searchDraft.value = ''
  refreshList()
}

const formatFloor = (house) => {
  if (house.floor && house.totalFloor) {
    return `${house.floor}/${house.totalFloor}层`
  }
  if (house.floor) {
    return `${house.floor}层`
  }
  return ''
}

const formatDistance = (distance) => {
  if (distance == null) return ''
  const numericDistance = Number(distance)
  if (!Number.isFinite(numericDistance)) return ''
  if (numericDistance < 1) {
    return `${Math.round(numericDistance * 1000)}m`
  }
  return `${numericDistance.toFixed(1)}km`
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
    syncAreaFromOptions()
  } catch (error) {
    areaOptions.value = [{ text: '区域', value: '', adcode: '' }]
  }
}

const syncFilterToUrl = () => {
  const query = {}
  if (filterValues.city) query.city = filterValues.city
  if (filterValues.cityAdcode) query.cityAdcode = filterValues.cityAdcode
  if (filterValues.keyword) query.keyword = filterValues.keyword
  if (filterValues.areaName) query.area = filterValues.areaName
  if (filterValues.area) query.areaAdcode = filterValues.area
  if (filterValues.priceKey) query.price = filterValues.priceKey
  if (filterValues.roomType) query.roomType = filterValues.roomType
  if (filterValues.rentType) query.rentType = filterValues.rentType
  if (filterValues.orientation) query.orientation = filterValues.orientation
  if (filterValues.decoration) query.decoration = filterValues.decoration
  if (filterValues.payMethod) query.payMethod = filterValues.payMethod
  if (filterValues.features.length > 0) query.features = filterValues.features.join(',')

  router.replace({ query: Object.keys(query).length > 0 ? query : {} })
}

const onLoad = async () => {
  if (finished.value || loading.value) return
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
      districtAdcode: filterValues.area || undefined,
      roomType: filterValues.roomType || undefined,
      rentType: filterValues.rentType || undefined,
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
    finished.value = true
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
  if (Array.isArray(value)) return value.map((item) => String(item).trim()).filter(Boolean)
  if (typeof value === 'string') return value.split(',').map((item) => item.trim()).filter(Boolean)
  return []
}

const syncFilterFromRouteQuery = (query = {}) => {
  const routeCity = typeof query.city === 'string' ? query.city.trim() : ''
  const routeCityAdcode = typeof query.cityAdcode === 'string' ? query.cityAdcode.trim() : ''
  const routeArea = typeof query.area === 'string' ? query.area.trim() : ''
  const routeAreaAdcode = typeof query.areaAdcode === 'string' ? query.areaAdcode.trim() : ''

  filterValues.city = routeCity || cityStore.selection.cityName || cityStore.currentCity
  filterValues.cityAdcode = routeCityAdcode || cityStore.selection.cityAdcode || ''
  filterValues.keyword = typeof query.keyword === 'string' ? query.keyword.trim() : ''

  if (routeAreaAdcode) {
    filterValues.area = routeAreaAdcode
    filterValues.areaName = extractLastDistrict(routeArea)
  } else if (looksLikeAdcode(routeArea)) {
    filterValues.area = routeArea
    filterValues.areaName = ''
  } else {
    filterValues.area = cityStore.selection.districtAdcode || ''
    filterValues.areaName = extractLastDistrict(routeArea || cityStore.selection.districtName || '')
  }

  filterValues.roomType = typeof query.roomType === 'string' ? query.roomType : ''
  filterValues.rentType = typeof query.rentType === 'string' ? query.rentType : ''
  filterValues.orientation = typeof query.orientation === 'string' ? query.orientation : ''
  filterValues.decoration = typeof query.decoration === 'string' ? query.decoration : ''
  filterValues.payMethod = normalizePayMethodValue(query.payMethod)
  filterValues.features = normalizeFeaturesQuery(query.features ?? query.feature)
  filterValues.priceKey = typeof query.price === 'string' ? query.price : ''
  searchDraft.value = filterValues.keyword

  tempMoreFilter.orientation = filterValues.orientation
  tempMoreFilter.decoration = filterValues.decoration
  tempMoreFilter.payMethod = filterValues.payMethod
  tempMoreFilter.features = [...filterValues.features]
}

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

const buildQuerySignature = (query = {}) => {
  const keys = ['city', 'cityAdcode', 'keyword', 'area', 'areaAdcode', 'roomType', 'rentType', 'orientation', 'decoration', 'payMethod', 'feature', 'features', 'price']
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
  if (Number.isFinite(value) && value > 0) return value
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
  loadDicts()
  loadSearchHistory()
  if (shouldRestoreFromDetail()) {
    savedScrollTop.value = readSavedScroll()
    if (savedScrollTop.value > 0) needRestoreAfterLoad.value = true
    clearRestoreFromDetail()
  }

  if (headerWrapperRef.value) {
    resizeObserver = new ResizeObserver((entries) => {
      for (let entry of entries) {
        if (entry.contentRect && entry.contentRect.height > 0) {
          headerHeight.value = Math.ceil(entry.contentRect.height)
        }
      }
    })
    resizeObserver.observe(headerWrapperRef.value)
  }

  if (list.value.length === 0 && !finished.value) onLoad()
  window.addEventListener('scroll', onScroll, { passive: true })
})

onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
  if (resizeObserver) {
    resizeObserver.disconnect()
  }
})

onActivated(() => {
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
      if (list.value.length > 0) restoreListScroll()
      else if (savedScrollTop.value > 0) needRestoreAfterLoad.value = true
      clearRestoreFromDetail()
    }
    if (list.value.length === 0 && !finished.value) onLoad()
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
// ========== System Design Tokens ==========
$sys-color-bg: #ffffff;
$sys-color-grouped-bg: #f2f2f7;
$sys-color-label-primary: #000000;
$sys-color-label-secondary: #3c3c43;
$sys-color-label-tertiary: #8e8e93;
$sys-color-separator: #c6c6c8;
// Interactive tint is returned to a primary brand color to avoid monotonous greyscale
$sys-color-tint: $primary-color;
$sys-color-blue: #007aff;
// Warm, explicit but mature price color
$sys-color-price: #e85d26;

$font-headline: 16px;
$font-body: 15px;
$font-subhead: 14px;
$font-footnote: 13px;
$font-caption: 12px;

$radius-sm: 4px;
$radius-md: 8px;

// ========== Utility Classes ==========
.sys-ml-1 { margin-left: 4px; }
.sys-ml-3 { margin-left: 12px; }

.sys-icon-tertiary { color: $sys-color-label-tertiary; font-size: 15px; }
.sys-icon-micro { color: $sys-color-label-secondary; font-size: 10px; }
.sys-loading-icon { color: $sys-color-label-tertiary !important; }

@mixin flex-center {
  display: flex;
  align-items: center;
  justify-content: center;
}

@mixin line-clamp($lines) {
  display: -webkit-box;
  -webkit-line-clamp: $lines;
  line-clamp: $lines;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

// ========== Layout ==========
.house-list-page {
  min-height: 100vh;
  background: $sys-color-bg;
  padding-bottom: env(safe-area-inset-bottom);
  color: $sys-color-label-primary;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
}

// ========== Header Group ==========
.sticky-header-container {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 100;
  background-color: $sys-color-bg;
  border-bottom: 0.5px solid $sys-color-separator;
  transition: transform 0.2s cubic-bezier(0.25, 0.1, 0.25, 1);
  will-change: transform;

  &.header--hidden {
    transform: translateY(-100%);
  }
}

.header-placeholder {
  height: 98px;
}

// --- Layer 1: True Primary Header Row ---
.primary-header-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  height: 54px;
  background: transparent;
}

.city-selector {
  display: flex;
  align-items: center;
  color: $sys-color-label-primary;
  font-size: $font-subhead;
  background: transparent;
  border: none;
  padding: 0;
  flex-shrink: 0;

  &:active {
    opacity: 0.5;
  }

  .city-name {
    max-width: 60px;
    font-weight: 500;
    @include line-clamp(1);
  }
}

.ios-search-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 1;
  height: 36px;
  padding: 0 12px;
  background-color: rgba(118, 118, 128, 0.12);
  border-radius: 10px;
  border: none;
  text-align: left;

  &:active {
    opacity: 0.7;
  }
}

.ios-search-text {
  flex: 1;
  font-size: $font-subhead;
  color: $sys-color-label-tertiary;
  @include line-clamp(1);

  &.has-keyword {
    color: $sys-color-label-primary;
  }
}

// --- Layer 2: Filter Bar ---
.filter-bar-wrapper {
  background: transparent;
}

.sys-filter-menu {
  height: 44px;
  box-shadow: none;
  background: transparent;

  :deep(.van-dropdown-menu__bar) {
    height: 44px;
    box-shadow: none;
    background: transparent;
  }

  :deep(.van-dropdown-menu__item) {
    justify-content: center;
  }

  :deep(.van-dropdown-menu__title) {
    font-size: $font-subhead;
    color: $sys-color-label-primary;
    padding: 0 4px;
  }

  :deep(.van-dropdown-menu__title--active) {
    color: $sys-color-tint;
    font-weight: 600;
  }

  :deep(.van-dropdown-item__option--active) {
    color: $sys-color-tint;
    background-color: $sys-color-grouped-bg;
    font-weight: 500;
  }

  :deep(.van-dropdown-item__icon) {
    color: $sys-color-tint;
  }
}

// --- Layer 3: Active Chips ---
.active-filter-row {
  display: flex;
  align-items: center;
  padding: 4px 16px 10px;
  background: $sys-color-bg;

  .chips-scroll {
    display: flex;
    gap: 8px;
    flex: 1;
    overflow-x: auto;
    scrollbar-width: none;
    -webkit-overflow-scrolling: touch;

    &::-webkit-scrollbar {
      display: none;
    }
  }

  .ios-chip {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    padding: 0 10px;
    height: 28px;
    background-color: rgba($sys-color-tint, 0.08);
    color: $sys-color-tint;
    border: none;
    border-radius: 6px;
    font-size: $font-caption;
    white-space: nowrap;

    .van-icon {
      font-size: 10px;
      color: rgba($sys-color-tint, 0.6);
    }

    &:active {
      background-color: #e5e5ea;
    }
  }

  .ios-btn-text {
    font-size: $font-footnote;
    color: $sys-color-label-tertiary;
    background: transparent;
    border: none;
    padding: 4px 0;
    white-space: nowrap;

    &:active {
      opacity: 0.5;
    }
  }
}

// ========== List Section ==========
.house-list-refresh {
  min-height: calc(100vh - 90px);
}

.list-result-count {
  padding: 12px 16px 4px;
  font-size: $font-footnote;
  color: $sys-color-label-tertiary;
}

.ios-list-item {
  display: flex;
  padding: 16px 16px 16px 0;
  margin-left: 16px;
  background: $sys-color-bg;
  position: relative;
  transition: background-color 0.2s;

  &::after {
    content: '';
    position: absolute;
    bottom: 0;
    left: 132px;
    right: -16px;
    height: 1px;
    background-color: $sys-color-separator;
    transform: scaleY(0.5);
  }

  &:active {
    background-color: #e5e5ea;
  }

  .item-media {
    width: 120px;
    height: 90px;
    border-radius: $radius-sm;
    background-color: $sys-color-grouped-bg;
    flex-shrink: 0;
    margin-right: 12px;
    position: relative;
    overflow: hidden;
    border: 0.5px solid rgba(0, 0, 0, 0.04);

    .media-img {
      width: 100%;
      height: 100%;
    }

    .media-tag {
      position: absolute;
      top: 0;
      left: 0;
      background-color: rgba(0, 0, 0, 0.6);
      color: #fff;
      font-size: 10px;
      padding: 2px 6px;
      border-bottom-right-radius: $radius-sm;
    }
  }

  .item-body {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding: 1px 0;
  }

  .item-title {
    font-size: $font-headline;
    font-weight: 500;
    color: $sys-color-label-primary;
    line-height: 1.3;
    margin-bottom: 4px;
    @include line-clamp(2);
  }

  .item-subtitle {
    font-size: $font-footnote;
    color: $sys-color-label-secondary;
    line-height: 1.4;
    margin-bottom: 2px;
    @include line-clamp(1);

    .divider {
      margin: 0 4px;
      color: $sys-color-label-tertiary;
    }
  }

  .item-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 4px;
    margin-bottom: 6px;

    .sys-tag {
      padding: 2px 4px;
      font-size: 10px;
      color: $sys-color-label-secondary;
      background-color: $sys-color-grouped-bg;
      border-radius: 2px;

      &.sys-tag-primary {
        color: $sys-color-tint;
        background-color: rgba($sys-color-tint, 0.08);
        font-weight: 500;
      }
    }
  }

  .item-price {
    font-size: 17px;
    font-weight: 600;
    color: $sys-color-price; // Use warm semantic price color
    margin-top: auto;

    .unit {
      font-size: $font-caption;
      font-weight: 400;
      color: $sys-color-label-secondary;
      margin-left: 2px;
    }
  }
}

.loading-more-status {
  padding: 16px 0;
  @include flex-center;
}

// ========== Fullscreen Search Modal (System Architecture) ==========
.sys-fullscreen-modal {
  width: 100%;
  height: 100%;
  background: $sys-color-bg;
  display: flex;
  flex-direction: column;
}

.search-modal-container {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding-top: env(safe-area-inset-top);
}

.search-modal-header {
  display: flex;
  align-items: center;
  padding: 10px 16px;
  border-bottom: 0.5px solid $sys-color-separator;

  .sys-btn-icon {
    background: transparent;
    border: none;
    padding: 4px 8px 4px 0;
    color: $sys-color-label-primary;
    @include flex-center;

    &:active {
      opacity: 0.5;
    }
  }

  .ios-search-input-wrap {
    flex: 1;
    display: flex;
    align-items: center;
    gap: 6px;
    height: 36px;
    padding: 0 12px;
    background-color: rgba(118, 118, 128, 0.12);
    border-radius: 10px;

    .ios-search-input {
      flex: 1;
      border: none;
      background: transparent;
      font-size: $font-body;
      color: $sys-color-label-primary;
      outline: none;

      &::placeholder {
        color: $sys-color-label-tertiary;
      }
    }

    .sys-btn-clear {
      background: transparent;
      border: none;
      padding: 0;
      color: $sys-color-separator;
      @include flex-center;
    }
  }

  .ios-btn-text {
    font-size: $font-body;
    color: $sys-color-blue; // System blue for actionable text
    background: transparent;
    border: none;
    padding: 8px 0 8px 12px;

    &:disabled {
      color: $sys-color-label-tertiary;
    }

    &:active:not(:disabled) {
      opacity: 0.5;
    }
  }
}

.search-modal-body {
  flex: 1;
  overflow-y: auto;
  background: $sys-color-grouped-bg;
}

.sys-list-group {
  margin-top: 24px;
}

.sys-list-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 16px 8px;
  font-size: $font-footnote;
  font-weight: 500;
  color: $sys-color-label-secondary;

  .ios-btn-text {
    font-size: $font-footnote;
    color: $sys-color-label-tertiary;
    background: transparent;
    border: none;
    padding: 0;

    &:active {
      opacity: 0.5;
    }
  }
}

.sys-list-content {
  border-top: 0.5px solid $sys-color-separator;
  border-bottom: 0.5px solid $sys-color-separator;
  background: $sys-color-bg;
}

.sys-list-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 12px 16px 12px 0;
  margin-left: 16px;
  background: transparent;
  border: none;
  border-bottom: 0.5px solid $sys-color-separator;
  text-align: left;

  &:last-child {
    border-bottom: none;
  }

  &:active {
    background-color: #e5e5ea;
  }

  .item-icon {
    font-size: 16px;
    color: $sys-color-label-tertiary;
  }

  .item-text {
    flex: 1;
    font-size: $font-body;
    color: $sys-color-label-primary;
  }
}

// ========== Dropdown Panel (More Filters) ==========
.more-filter-panel {
  padding: 16px 16px 24px;
  background: $sys-color-bg;

  .filter-group {
    margin-bottom: 24px;

    .group-title {
      font-size: $font-subhead;
      font-weight: 500;
      color: $sys-color-label-primary;
      margin-bottom: 12px;
    }

    .group-options {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 10px;

      .opt-btn {
        @include flex-center;
        height: 32px;
        background: $sys-color-grouped-bg;
        border: none;
        border-radius: 6px;
        font-size: $font-footnote;
        color: $sys-color-label-primary;
        transition: none;

        &.active {
          background: rgba($sys-color-tint, 0.1);
          color: $sys-color-tint;
          font-weight: 500;
        }

        &:active {
          opacity: 0.7;
        }
      }
    }
  }

  .filter-footer {
    display: flex;
    gap: 12px;

    .action-btn {
      flex: 1;
      height: 44px;
      border-radius: $radius-md;
      font-size: $font-body;
      font-weight: 500;
      border: none;

      &.btn-reset {
        background: $sys-color-grouped-bg;
        color: $sys-color-label-primary;
      }

      &.btn-confirm {
        background: $sys-color-tint;
        color: #fff;
      }

      &:active {
        opacity: 0.8;
      }
    }
  }
}

// ========== Empty State ==========
.empty-actions {
  display: flex;
  justify-content: center;
  margin-top: 16px;

  .ios-btn-secondary {
    padding: 8px 16px;
    background: transparent;
    border: 1px solid $sys-color-separator;
    color: $sys-color-label-secondary;
    border-radius: 16px;
    font-size: $font-footnote;

    &:active {
      background: $sys-color-grouped-bg;
    }
  }
}
</style>
