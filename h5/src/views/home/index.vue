<template>
  <div class="home-page">
    <!-- 头部 -->
    <header class="header">
      <div class="header-left" @click="goSelectCity">
        <van-icon name="location-o" size="15" />
        <span class="city">{{ currentCity }}</span>
        <van-icon name="arrow-down" size="10" />
      </div>
      <div class="header-title">
        <span class="brand-icon">
          <van-icon name="home-o" size="14" />
          <van-icon name="like" size="8" class="heart-icon" />
        </span>
        <span class="brand-text">此心安处</span>
      </div>
      <div class="header-right" @click="goMessage">
        <van-badge :content="messageStore.totalUnread || ''" :show-zero="false" :offset="[-2, 2]">
          <van-icon name="bell-o" size="20" />
        </van-badge>
      </div>
    </header>

    <!-- 搜索栏 -->
    <div class="search-section">
      <div class="search-bar">
        <van-icon name="search" size="16" color="#16a085" />
        <input
          v-model.trim="searchKeyword"
          class="search-input"
          type="text"
          placeholder="搜索小区、商圈、地铁站"
          @keyup.enter="submitSearch"
        />
        <button class="search-btn" type="button" @click="submitSearch">搜索</button>
      </div>
      <div class="hot-tags">
        <span class="tag-label">热门:</span>
        <span
          class="tag-item"
          v-for="tag in hotSearchTags"
          :key="tag.value"
          @click="handleHotTag(tag)"
        >{{ tag.label }}</span>
      </div>
    </div>

    <!-- 主内容 -->
    <main class="main">
      <!-- 快捷入口 -->
      <div class="nav-entries">
        <div
          class="nav-item"
          v-for="nav in navList"
          :key="nav.id"
          @click="handleNavClick(nav)"
        >
          <van-icon :name="nav.icon" size="24" color="#333" />
          <span>{{ nav.name }}</span>
        </div>
      </div>

      <!-- Banner -->
      <div class="banner" v-if="banners.length">
        <van-swipe :autoplay="5000" :show-indicators="banners.length > 1">
          <van-swipe-item v-for="item in banners" :key="item.id">
            <div class="banner-card" @click="handleBannerClick(item)">
              <div class="banner-text">
                <span class="banner-tag">{{ item.tag }}</span>
                <p class="banner-title">{{ item.title }}</p>
                <p class="banner-desc">{{ item.desc }}</p>
              </div>
              <van-icon name="arrow" class="banner-arrow" />
            </div>
          </van-swipe-item>
        </van-swipe>
      </div>

      <!-- 数据条 -->
      <div class="stats-row">
        <div class="stat" v-for="stat in stats" :key="stat.label">
          <span class="stat-value">{{ stat.value }}</span>
          <span class="stat-label">{{ stat.label }}</span>
        </div>
      </div>

      <!-- 分割线 -->
      <div class="divider"></div>

      <!-- 个性化推荐 -->
      <section class="section recommend-section" v-if="recommendList.length > 0">
        <div class="section-header">
          <h2 class="section-title">
            <i class="title-dot"></i>
            {{ recommendTitle }}
          </h2>
          <span class="section-more" @click="goRecommendMore">
            更多 <van-icon name="arrow" size="11" />
          </span>
        </div>

        <div class="recommend-scroll">
          <div
            class="recommend-card"
            v-for="house in recommendList"
            :key="house.id"
            @click="goHouseDetail(house.id)"
          >
            <div class="recommend-cover">
              <van-image :src="house.coverImage" fit="cover" lazy-load />
            </div>
            <div class="recommend-info">
              <p class="recommend-title">{{ house.title }}</p>
              <p class="recommend-meta">{{ house.roomType }} · {{ house.area }}㎡</p>
              <p class="recommend-price">
                <span class="price-num">¥{{ house.monthlyRent }}</span>
                <span class="price-unit">/月</span>
              </p>
            </div>
          </div>
        </div>
      </section>

      <!-- 精选房源 -->
      <section class="section">
        <div class="section-header">
          <h2 class="section-title">
            <i class="title-dot"></i>
            精选房源
          </h2>
          <div class="section-tabs">
            <span
              v-for="tab in tabs"
              :key="tab.key"
              :class="['tab', { active: activeTab === tab.key }]"
              @click="switchTab(tab.key)"
            >{{ tab.name }}</span>
          </div>
        </div>

        <div class="house-list">
          <div
            class="house-card"
            v-for="house in displayList"
            :key="house.id"
            @click="goHouseDetail(house.id)"
          >
            <div class="card-cover">
              <van-image :src="house.coverImage" fit="cover" lazy-load />
              <span class="cover-tag" v-if="house.badge">{{ house.badge }}</span>
              <div class="cover-fav" @click.stop="toggleFavorite(house)">
                <van-icon
                  :name="house.isFavorite ? 'like' : 'like-o'"
                  :color="house.isFavorite ? '#ff4d4f' : '#fff'"
                  :class="{ 'fav-animate': house.isFavorite }"
                />
              </div>
            </div>

            <div class="card-body">
              <h3 class="house-title">{{ house.title }}</h3>
              <p class="house-meta">
                <span class="meta-item">{{ house.roomType }}</span>
                <span class="meta-dot">·</span>
                <span class="meta-item">{{ house.area }}㎡</span>
                <span class="meta-dot">·</span>
                <span class="meta-item">{{ house.floor }}</span>
              </p>
              <p class="house-location">
                <van-icon name="location-o" size="11" />
                {{ house.district }}
              </p>
              <div class="card-footer">
                <div class="house-tags">
                  <span v-for="tag in house.tags.slice(0, 3)" :key="tag" class="tag-item">
                    {{ tag }}
                  </span>
                </div>
                <div class="house-price">
                  <span class="price-currency">¥</span>
                  <span class="price-num">{{ house.monthlyRent }}</span>
                  <span class="price-unit">/月</span>
                </div>
              </div>
            </div>
          </div>
          <van-empty v-if="!loading && displayList.length === 0" description="暂无房源" />
        </div>

        <div class="view-all" @click="goHouseList">
          查看全部房源
          <van-icon name="arrow" size="12" />
        </div>
      </section>

      <!-- 热门商圈 -->
      <section class="section">
        <div class="section-header">
          <h2 class="section-title">
            <i class="title-dot"></i>
            热门商圈
          </h2>
          <span class="section-more" @click="goAreaList">
            更多 <van-icon name="arrow" size="11" />
          </span>
        </div>

        <div class="area-list">
          <div
            class="area-item"
            v-for="area in hotAreas"
            :key="area.id"
            @click="goAreaHouse(area)"
          >
            <span class="area-name">{{ area.name }}</span>
            <span class="area-count">{{ area.count }}套</span>
          </div>
        </div>
      </section>

      <!-- 租房须知 -->
      <section class="section section-guide">
        <div class="section-header">
          <h2 class="section-title">
            <i class="title-dot"></i>
            租房须知
          </h2>
        </div>
        <div class="guide-list">
          <div
            class="guide-item"
            v-for="g in guideList"
            :key="g.id"
            @click="goGuideDetail(g.id)"
          >
            <span class="guide-title">{{ g.title }}</span>
            <van-icon name="arrow" size="12" color="#ccc" />
          </div>
        </div>
      </section>

      <div class="footer-safe"></div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showSuccessToast, showFailToast } from 'vant'
import { getHouseList, getHomeStats, getDictList } from '@/api/house'
import { getHistoryPage } from '@/api/history'
import { addFavorite, removeFavorite, batchGetFavoriteStatus } from '@/api/favorite'
import { useUserStore } from '@/stores/user'
import { useCityStore } from '@/stores/city'
import { useMessageStore } from '@/stores/message'

defineOptions({
  name: 'Home'
})

const router = useRouter()
const userStore = useUserStore()
const cityStore = useCityStore()
const messageStore = useMessageStore()

const activeTab = ref('recommend')
const displayList = ref([])
const loading = ref(false)
const searchKeyword = ref('')

// 个性化推荐
const recommendList = ref([])
const recommendLoading = ref(false)
const recommendTitle = computed(() => userStore.isLogin ? '最近浏览' : '猜你喜欢')

const currentCity = computed(() => cityStore.displayName || cityStore.currentCity)

const buildCityQuery = () => {
  const city = cityStore.selection.cityName || cityStore.currentCity
  const district = cityStore.selection.districtName
  const query = {}
  if (city) query.city = city
  if (district) query.area = district
  return query
}

const tabs = [
  { key: 'recommend', name: '推荐' },
  { key: 'new', name: '新上' },
  { key: 'nearby', name: '附近' }
]

const navList = ref([
  { id: 1, name: '整租', icon: 'wap-home-o' },
  { id: 2, name: '合租', icon: 'friends-o' },
  { id: 3, name: '地图', icon: 'location-o' },
  { id: 4, name: '出租', icon: 'add-o' }
])

const banners = ref([
  { id: 1, tag: '平台特色', title: '真实房源认证', desc: '每套房源实地验证，拒绝虚假信息', target: '/house' },
  { id: 2, tag: '服务保障', title: '在线签约合同', desc: '电子合同备案，权益有保障', target: '/user/agreements' }
])

const stats = ref([
  { value: '...', label: '真实房源' },
  { value: '...', label: '好评率' },
  { value: '...', label: '响应' }
])

const hotAreas = ref([])

const guideList = ref([])

const hotSearchTags = ref([
  { label: '地铁房', value: '地铁', type: 'feature' },
  { label: '押一付一', value: '押一付一', type: 'payMethod' }
])

// Fetch Data
const fetchHouses = async (params = {}) => {
  loading.value = true
  try {
    const res = await getHouseList({
      pageSize: 5,
      ...params
    })

    // 适配游标分页返回格式
    const list = res.data?.list || []

    // Map basic data first
    const mappedList = list.map(item => ({
       id: item.id,
       title: item.title,
       coverImage: item.coverUrl || 'https://picsum.photos/400/260',
       monthlyRent: item.rent,
       roomType: `${item.roomNum}室${item.hallNum}厅`,
       area: item.area,
       floor: item.floor || '中层',
       district: item.district,
       tags: item.tags || [],
       badge: item.id % 2 === 0 ? '热推' : '', // Mock badge
       isFavorite: false
    }))

    // If logged in, batch fetch favorite status (optimized: 1 request instead of N)
    if (userStore.isLogin && mappedList.length > 0) {
      try {
        const houseIds = mappedList.map(item => item.id)
        const statusRes = await batchGetFavoriteStatus(houseIds)
        const statusMap = statusRes.data || {}
        mappedList.forEach(item => {
          item.isFavorite = statusMap[item.id] === true
        })
      } catch (err) {
        console.error('Failed to batch fetch favorite statuses', err)
      }
    }

    displayList.value = mappedList
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

const switchTab = (key) => {
  activeTab.value = key
  let params = {}
  if (key === 'new') {
    params = { sort: 'createTime', order: 'desc' }
  }
  fetchHouses(params)
}

const toggleFavorite = async (house) => {
  if (!userStore.isLogin) {
    router.push('/login')
    return
  }
  
  try {
    if (house.isFavorite) {
      await removeFavorite(house.id)
      house.isFavorite = false
      showToast({ message: '已取消', icon: 'close' })
    } else {
      await addFavorite(house.id)
      house.isFavorite = true
      showSuccessToast({ message: '已收藏', icon: 'like' })
    }
  } catch (error) {
    showFailToast('操作失败')
  }
}

const submitSearch = () => {
  const keyword = searchKeyword.value.trim()
  const query = buildCityQuery()
  if (keyword) query.keyword = keyword
  router.push({ path: '/house', query })
}
const goMessage = () => router.push('/message')
const goHouseList = () => router.push({ path: '/house', query: buildCityQuery() })
const goHouseDetail = (id) => router.push(`/house/${id}`)
const goSelectCity = () => router.push('/city/select')
const goAreaHouse = (area) => router.push({ path: '/house', query: { ...buildCityQuery(), area: area.name } })
const goAreaList = () => showToast({ message: '更多商圈功能开发中', icon: 'apps-o' })
const goGuideDetail = (id) => {
  if (!id) {
    showToast({ message: '须知内容不存在', icon: 'warning-o' })
    return
  }
  router.push(`/guide/${encodeURIComponent(id)}`)
}
const handleNavClick = (nav) => {
  if (nav.name === '出租') {
    router.push('/landlord/publish')
  } else {
    showToast({ message: `${nav.name}功能开发中`, icon: 'smile-o' })
  }
}
const handleBannerClick = (item) => {
  if (item.target === '/user/agreements' && !userStore.isLogin) {
    showToast({ message: '请先登录后查看合同', icon: 'warning-o' })
    router.push('/login')
    return
  }
  router.push(item.target)
}

const handleHotTag = (tag) => {
  const query = buildCityQuery()
  if (tag.type === 'feature') {
    query.keyword = tag.value
  } else if (tag.type === 'payMethod') {
    query.keyword = tag.value
  } else if (tag.type === 'roomType') {
    query.roomType = tag.value
  } else {
    query.keyword = tag.value
  }
  router.push({ path: '/house', query })
}

// 获取个性化推荐
const fetchRecommend = async () => {
  recommendLoading.value = true
  try {
    if (userStore.isLogin) {
      // 已登录：获取浏览历史
      const res = await getHistoryPage({ pageNo: 1, pageSize: 6 })
      const records = res.data?.records || []
      recommendList.value = records.map(item => ({
        id: item.houseId,
        title: item.title,
        coverImage: item.coverUrl || 'https://picsum.photos/200/150',
        monthlyRent: item.rent,
        roomType: item.roomNum && item.hallNum ? `${item.roomNum}室${item.hallNum}厅` : '',
        area: item.area || ''
      }))
    } else {
      // 未登录：获取热门推荐（适配游标分页）
      const res = await getHouseList({ pageSize: 6 })
      const records = res.data?.list || []
      recommendList.value = records.map(item => ({
        id: item.id,
        title: item.title,
        coverImage: item.coverUrl || 'https://picsum.photos/200/150',
        monthlyRent: item.rent,
        roomType: `${item.roomNum}室${item.hallNum}厅`,
        area: item.area
      }))
    }
  } catch (error) {
    console.error('获取推荐数据失败:', error)
  } finally {
    recommendLoading.value = false
  }
}

const goRecommendMore = () => {
  if (userStore.isLogin) {
    router.push('/user/history')
  } else {
    router.push('/house')
  }
}

// 获取首页统计数据
const fetchHomeStats = async () => {
  try {
    const res = await getHomeStats()
    const data = res.data
    if (data) {
      // 更新统计数据
      stats.value = [
        { value: data.houseCountText || '0+', label: '真实房源' },
        { value: data.goodRateText || '98%', label: '好评率' },
        { value: data.avgResponseText || '24h', label: '响应' }
      ]
      // 更新热门商圈
      if (data.hotAreas && data.hotAreas.length > 0) {
        hotAreas.value = data.hotAreas.map((area, index) => ({
          id: index + 1,
          name: area.name,
          count: area.count
        }))
      }
    }
  } catch (error) {
    console.error('获取首页统计数据失败', error)
    // 失败时使用默认值
    stats.value = [
      { value: '50000+', label: '真实房源' },
      { value: '98%', label: '好评率' },
      { value: '24h', label: '响应' }
    ]
  }
}

// 获取租房须知列表
const fetchGuideList = async () => {
  try {
    const res = await getDictList('rent_guide')
    if (Array.isArray(res.data) && res.data.length > 0) {
      guideList.value = res.data.map((item, index) => ({
        id: String(item.value ?? index + 1),
        title: item.label || item.name || `租房须知 ${index + 1}`
      }))
    } else {
      guideList.value = []
    }
  } catch (error) {
    console.error('获取租房须知失败', error)
    // 失败时使用默认值
    guideList.value = [
      { id: 'contract_tips', title: '签约前必看：租房合同注意事项' },
      { id: 'rent_reference', title: '北京各区租金水平参考' },
      { id: 'fake_house_tips', title: '如何识别虚假房源信息' }
    ]
  }
}

onMounted(() => {
  fetchHouses()
  fetchRecommend()
  fetchHomeStats()
  fetchGuideList()
  messageStore.fetchUnreadCount()
})
</script>

<style lang="scss" scoped>
// ============ 字体导入 ============
@import url('https://cdn.jsdelivr.net/npm/lxgw-wenkai-webfont@1.1.0/lxgwwenkai-regular.css');

// ============ Design Tokens (使用全局变量) ============
$primary: $primary-color;
$primary-light: $primary-color-bg;
$primary-medium: lighten($primary-color, 15%);
$danger: $danger-color;

$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;

$bg-page: #f7f8fa;
$bg-card: #fff;
$bg-muted: #f5f5f5;
$border: #eee;

$radius-sm: 6px;
$radius-md: 10px;
$radius-lg: 14px;

$shadow-card: 0 2px 12px rgba(0, 0, 0, 0.06);

// ============ Page ============
.home-page {
  min-height: 100vh;
  background: $bg-page;
}

// ============ Header ============
.header {
  position: sticky;
  top: 0;
  z-index: 100;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 50px;
  padding: 0 16px;
  background: $bg-card;
  border-bottom: 1px solid $border;

  .header-left {
    min-width: 0;
    max-width: calc(50% - 84px);
    display: flex;
    align-items: center;
    gap: 3px;
    font-size: 14px;
    color: $text-1;
    overflow: hidden;

    .city {
      display: inline-block;
      min-width: 0;
      max-width: 100%;
      font-weight: 600;
      margin: 0 2px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }

  .header-title {
    position: absolute;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    align-items: center;
    gap: 6px;
    max-width: 120px;
    pointer-events: none;

    .brand-icon {
      position: relative;
      display: flex;
      align-items: center;
      color: $primary;

      .heart-icon {
        position: absolute;
        top: -4px;
        right: -6px;
        color: #ff6b6b;
      }
    }

    .brand-text {
      font-family: 'LXGW WenKai', 'PingFang SC', serif;
      font-size: 17px;
      font-weight: 600;
      background: linear-gradient(135deg, $primary, #1abc9c);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
      background-clip: text;
      letter-spacing: 2px;
    }
  }

  .header-right {
    flex: 0 0 auto;
    padding: 6px;
    color: $text-1;
  }
}

// ============ Search Section ============
.search-section {
  background: $bg-card;
  padding: 12px 16px 16px;
  margin-bottom: 12px;
}

.search-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  background: $bg-muted;
  border-radius: 24px;
  box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.05);
  transition: all 0.2s;

  &:active {
    background: #eee;
  }

  .search-input {
    flex: 1;
    font-size: 14px;
    color: $text-1;
    background: transparent;
    border: none;
    outline: none;
  }

  .search-btn {
    height: 28px;
    padding: 0 12px;
    border-radius: 14px;
    border: none;
    background: $primary;
    color: #fff;
    font-size: 12px;
    line-height: 28px;
  }
}

.hot-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  overflow-x: auto;
  white-space: nowrap;
  -webkit-overflow-scrolling: touch;

  &::-webkit-scrollbar {
    display: none;
  }

  .tag-label {
    font-size: 12px;
    color: $text-3;
    flex-shrink: 0;
  }

  .tag-item {
    flex-shrink: 0;
    padding: 4px 10px;
    font-size: 12px;
    color: $text-2;
    background: rgba($primary, 0.08);
    border-radius: 12px;
    transition: all 0.2s;

    &:active {
      background: rgba($primary, 0.15);
      color: $primary;
    }
  }
}

// ============ Main ============
.main {
  padding: 0 16px;
}

// ============ Nav ============
.nav-entries {
  display: flex;
  justify-content: space-around;
  padding: 16px 0 20px;

  .nav-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;

    span {
      font-size: 12px;
      color: $text-2;
    }

    &:active {
      opacity: 0.7;
    }
  }
}

// ============ Banner ============
.banner {
  margin-bottom: 20px;

  :deep(.van-swipe__indicator) {
    background: rgba(0, 0, 0, 0.15);
  }

  :deep(.van-swipe__indicator--active) {
    background: $primary;
  }

  .banner-card {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 16px 18px;
    background: linear-gradient(135deg, $primary-light 0%, $primary-medium 100%);
    border-radius: $radius-md;
  }

  .banner-text {
    .banner-tag {
      display: inline-block;
      padding: 2px 6px;
      font-size: 10px;
      color: $bg-card;
      background: $primary;
      border-radius: 3px;
      margin-bottom: 6px;
    }

    .banner-title {
      font-size: 16px;
      font-weight: 600;
      color: $text-1;
      margin-bottom: 4px;
    }

    .banner-desc {
      font-size: 12px;
      color: $text-2;
    }
  }

  .banner-arrow {
    color: $primary;
    font-size: 14px;
  }
}

// ============ Stats ============
.stats-row {
  display: flex;
  justify-content: space-around;
  padding: 10px 0 16px;

  .stat {
    text-align: center;

    .stat-value {
      display: block;
      font-size: 15px;
      font-weight: 700;
      color: $primary;
    }

    .stat-label {
      font-size: 11px;
      color: $text-3;
    }
  }
}

// ============ Divider ============
.divider {
  height: 8px;
  margin: 0 -16px 20px;
  background: $bg-page;
}

// ============ Recommend Section ============
.recommend-section {
  .recommend-scroll {
    display: flex;
    gap: 12px;
    overflow-x: auto;
    padding-bottom: 4px;
    -webkit-overflow-scrolling: touch;

    &::-webkit-scrollbar {
      display: none;
    }
  }

  .recommend-card {
    flex-shrink: 0;
    width: 140px;
    background: $bg-card;
    border-radius: $radius-md;
    overflow: hidden;
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
    transition: transform 0.2s;

    &:active {
      transform: scale(0.97);
    }

    .recommend-cover {
      width: 100%;
      height: 100px;

      :deep(.van-image) {
        width: 100%;
        height: 100%;
      }
    }

    .recommend-info {
      padding: 10px;

      .recommend-title {
        font-size: 13px;
        font-weight: 500;
        color: $text-1;
        line-height: 1.3;
        margin-bottom: 4px;
        display: -webkit-box;
        -webkit-line-clamp: 1;
        line-clamp: 1;
        -webkit-box-orient: vertical;
        overflow: hidden;
      }

      .recommend-meta {
        font-size: 11px;
        color: $text-3;
        margin-bottom: 6px;
      }

      .recommend-price {
        .price-num {
          font-size: 15px;
          font-weight: 700;
          color: $danger;
        }

        .price-unit {
          font-size: 10px;
          color: $text-3;
        }
      }
    }
  }
}

// ============ Section ============
.section {
  margin-bottom: 28px;

  .section-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 14px;
  }

  .section-title {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 17px;
    font-weight: 700;
    color: $text-1;

    .title-dot {
      width: 4px;
      height: 16px;
      background: $primary;
      border-radius: 2px;
    }
  }

  .section-more {
    display: flex;
    align-items: center;
    gap: 2px;
    font-size: 12px;
    color: $text-3;

    &:active {
      opacity: 0.7;
    }
  }

  .section-tabs {
    display: flex;
    gap: 18px;

    .tab {
      font-size: 13px;
      color: $text-3;
      padding-bottom: 4px;
      border-bottom: 2px solid transparent;
      transition: all 0.2s;

      &.active {
        color: $primary;
        font-weight: 600;
        border-color: $primary;
      }

      &:active {
        opacity: 0.7;
      }
    }
  }
}

// ============ House Card ============
.house-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.house-card {
  background: $bg-card;
  border-radius: $radius-lg;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  transition: transform 0.2s, box-shadow 0.2s;

  &:active {
    transform: scale(0.98);
    box-shadow: 0 1px 6px rgba(0, 0, 0, 0.1);
  }

  .card-cover {
    position: relative;
    height: 180px;

    :deep(.van-image) {
      width: 100%;
      height: 100%;
    }

    :deep(.van-image__img) {
      border-radius: $radius-lg $radius-lg 0 0;
    }

    .cover-tag {
      position: absolute;
      top: 0;
      left: 0;
      padding: 5px 12px;
      font-size: 11px;
      font-weight: 600;
      color: #fff;
      background: linear-gradient(135deg, $primary, #1abc9c);
      border-radius: $radius-lg 0 $radius-sm 0;
    }

    .cover-fav {
      position: absolute;
      top: 10px;
      right: 10px;
      width: 32px;
      height: 32px;
      border-radius: 50%;
      background: rgba(0, 0, 0, 0.3);
      backdrop-filter: blur(4px);
      display: flex;
      align-items: center;
      justify-content: center;
      transition: all 0.2s;

      .van-icon {
        font-size: 16px;
        transition: transform 0.3s cubic-bezier(0.68, -0.55, 0.265, 1.55);
      }

      .fav-animate {
        animation: heartBeat 0.4s ease-in-out;
      }

      &:active {
        transform: scale(0.9);
      }
    }
  }

  .card-body {
    padding: 14px 16px 16px;

    .house-title {
      font-size: 16px;
      font-weight: 600;
      color: $text-1;
      line-height: 1.4;
      margin-bottom: 8px;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .house-meta {
      display: flex;
      align-items: center;
      font-size: 13px;
      color: $text-2;
      margin-bottom: 6px;

      .meta-item {
        color: $text-2;
      }

      .meta-dot {
        margin: 0 6px;
        color: #ddd;
      }
    }

    .house-location {
      display: flex;
      align-items: center;
      gap: 3px;
      font-size: 12px;
      color: $text-3;
      margin-bottom: 12px;
    }

    .card-footer {
      display: flex;
      align-items: flex-end;
      justify-content: space-between;
    }

    .house-tags {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;

      .tag-item {
        padding: 3px 8px;
        font-size: 10px;
        color: $primary;
        background: rgba($primary, 0.1);
        border-radius: 3px;
        border: 0.5px solid rgba($primary, 0.2);
      }
    }

    .house-price {
      display: flex;
      align-items: baseline;

      .price-currency {
        font-size: 13px;
        font-weight: 600;
        color: $danger;
      }

      .price-num {
        font-size: 22px;
        font-weight: 700;
        color: $danger;
        margin-left: 1px;
      }

      .price-unit {
        font-size: 11px;
        color: $text-3;
        margin-left: 2px;
      }
    }
  }
}

@keyframes heartBeat {
  0% { transform: scale(1); }
  25% { transform: scale(1.3); }
  50% { transform: scale(1); }
  75% { transform: scale(1.2); }
  100% { transform: scale(1); }
}

// ============ View All ============
.view-all {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-top: 16px;
  padding: 12px;
  font-size: 13px;
  color: $primary;
  background: $bg-card;
  border-radius: $radius-md;
  border: 1px solid $border;

  &:active {
    background: $bg-muted;
  }
}

// ============ Area List ============
.area-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;

  .area-item {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px 14px;
    background: $bg-card;
    border-radius: $radius-sm;
    border: 1px solid $border;
    transition: background 0.15s;

    .area-name {
      font-size: 13px;
      font-weight: 500;
      color: $text-1;
    }

    .area-count {
      font-size: 11px;
      color: $text-3;
    }

    &:active {
      background: $bg-muted;
    }
  }
}

// ============ Guide List ============
.section-guide {
  .guide-list {
    background: $bg-card;
    border-radius: $radius-md;
    border: 1px solid $border;
  }

  .guide-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 14px 16px;
    transition: background 0.15s;

    &:not(:last-child) {
      border-bottom: 1px solid $border;
    }

    .guide-title {
      font-size: 13px;
      color: $text-2;
    }

    &:active {
      background: $bg-muted;
    }
  }
}

// ============ Footer ============
.footer-safe {
  height: 20px;
}
</style>
