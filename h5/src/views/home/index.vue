<template>
  <div class="home-page">
    <!-- 头部 -->
    <HomeHeader
      :current-city="currentCity"
      :unread-count="messageStore.totalUnread"
      @select-city="goSelectCity"
      @go-message="goMessage"
    />

    <!-- 搜索栏 -->
    <SearchBar
      v-model="searchKeyword"
      :hot-tags="hotSearchTags"
      @search="submitSearch"
      @tag-click="handleHotTag"
    />

    <!-- 主内容 -->
    <main class="main">
      <!-- 快捷入口 -->
      <QuickNav :list="navList" @click="handleNavClick" />

      <!-- Banner -->
      <HomeBanner :list="banners" @click="handleBannerClick" />

      <!-- 平台保障 -->
      <GuaranteeSection />

      <!-- 数据条 -->
      <StatsRow :stats="stats" />

      <!-- 分割线 -->
      <div class="divider"></div>

      <!-- 个性化推荐 -->
      <RecommendSection
        :title="recommendTitle"
        :list="recommendList"
        @click="goHouseDetail"
        @more="goRecommendMore"
      />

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
          <template v-if="loading">
            <SkeletonHouseCard v-for="i in 3" :key="'skeleton-' + i" />
          </template>
          <template v-else>
            <HouseCard
              v-for="house in displayList"
              :key="house.id"
              :house="house"
              @click="goHouseDetail"
              @favorite="toggleFavorite"
            />
          </template>
          <van-empty v-if="!loading && displayList.length === 0" description="暂无房源" />
        </div>

        <div class="view-all" @click="goHouseList">
          查看全部房源
          <van-icon name="arrow" size="12" />
        </div>
      </section>

      <!-- 热门商圈 -->
      <HotAreaSection
        :list="hotAreas"
        @click="goAreaHouse"
        @more="goAreaList"
      />

      <!-- 租房须知 -->
      <GuideSection :list="guideList" @click="goGuideDetail" />

      <div class="footer-safe"></div>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import HomeHeader from './components/HomeHeader.vue'
import SearchBar from './components/SearchBar.vue'
import QuickNav from './components/QuickNav.vue'
import HomeBanner from './components/HomeBanner.vue'
import StatsRow from './components/StatsRow.vue'
import GuaranteeSection from './components/GuaranteeSection.vue'
import RecommendSection from './components/RecommendSection.vue'
import HouseCard from './components/HouseCard.vue'
import SkeletonHouseCard from './components/SkeletonHouseCard.vue'
import HotAreaSection from './components/HotAreaSection.vue'
import GuideSection from './components/GuideSection.vue'
import { useHomeData } from './composables/useHomeData'
import { useHomeNavigation } from './composables/useHomeNavigation'
import { useMessageStore } from '@/stores/message'
import { useUserStore } from '@/stores/user'

defineOptions({
  name: 'Home'
})

const router = useRouter()
const messageStore = useMessageStore()
const userStore = useUserStore()

const searchKeyword = ref('')

const tabs = [
  { key: 'recommend', name: '推荐' },
  { key: 'new', name: '新上' },
  { key: 'nearby', name: '附近' }
]

const navList = ref([
  { id: 1, name: '整租', icon: 'wap-home-o', desc: '整套房' },
  { id: 2, name: '合租', icon: 'friends-o', desc: '单间' },
  { id: 3, name: '地图', icon: 'location-o', desc: '找房' },
  { id: 4, name: '出租', icon: 'add-o', desc: '发布' }
])

const banners = ref([
  { id: 1, tag: '平台特色', title: '真实房源认证', desc: '每套房源实地验证，拒绝虚假信息', target: '/house' },
  { id: 2, tag: '服务保障', title: '在线签约合同', desc: '电子合同备案，权益有保障', target: '/user/agreements' }
])

const hotSearchTags = ref([
  { label: '地铁房', value: '地铁', type: 'feature' },
  { label: '押一付一', value: 'y1f1', type: 'payMethod' }
])

const {
  displayList,
  loading,
  activeTab,
  recommendList,
  recommendTitle,
  stats,
  hotAreas,
  guideList,
  currentCity,
  buildCityQuery,
  fetchHouses,
  switchTab,
  toggleFavorite,
  fetchRecommend,
  fetchHomeStats,
  fetchGuideList
} = useHomeData()

const {
  goMessage,
  goHouseDetail,
  goSelectCity,
  goAreaList,
  goGuideDetail,
  handleNavClick,
  handleBannerClick,
  goRecommendMore
} = useHomeNavigation()

const goHouseList = () => router.push({ path: '/house', query: buildCityQuery() })

const goAreaHouse = (area) => {
  const query = {
    ...buildCityQuery(),
    area: area.name
  }
  if (area.adcode) {
    query.areaAdcode = area.adcode
  }
  router.push({ path: '/house', query })
}

const handleHotTag = (tag) => {
  const query = buildCityQuery()
  if (tag.type === 'feature') {
    query.keyword = tag.value
  } else if (tag.type === 'payMethod') {
    query.payMethod = tag.value
  } else if (tag.type === 'roomType') {
    query.roomType = tag.value
  } else {
    query.keyword = tag.value
  }
  router.push({ path: '/house', query })
}

const submitSearch = (keyword) => {
  const query = buildCityQuery()
  if (keyword) query.keyword = keyword
  router.push({ path: '/house', query })
}

onMounted(async () => {
  // 第一优先级：房源列表（首屏核心内容）
  await fetchHouses()

  // 第二优先级：并行加载
  Promise.all([
    fetchHomeStats(),
    fetchRecommend()
  ])

  // 第三优先级：延迟加载非首屏内容
  setTimeout(() => {
    fetchGuideList()
    if (userStore.isLogin) {
      messageStore.fetchUnreadCount()
    }
  }, 500)
})
</script>

<style lang="scss" scoped>
@use 'sass:color';

$primary: $primary-color;
$text-1: #1a1a1a;
$text-3: #999;
$bg-page: #f7f8fa;
$bg-card: #fff;
$bg-muted: #f5f5f5;
$border: #eee;
$radius-md: 10px;

.home-page {
  min-height: 100vh;
  background: $bg-page;
}

.main {
  padding: 0 16px;
}

.divider {
  height: 8px;
  margin: 0 -16px 20px;
  background: $bg-page;
}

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

  .section-tabs {
    display: flex;
    gap: 18px;

    .tab {
      // 触控热区扩展至 44x44px
      min-height: 44px;
      display: inline-flex;
      align-items: center;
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

.house-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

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

.footer-safe {
  height: 20px;
}
</style>
