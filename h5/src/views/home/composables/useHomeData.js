import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showSuccessToast, showFailToast } from 'vant'
import { getHouseList, getHomeStats, getDictList, getNearbyHouses } from '@/api/house'
import { getHistoryPage } from '@/api/history'
import { addFavorite, removeFavorite, batchGetFavoriteStatus } from '@/api/favorite'
import { useUserStore } from '@/stores/user'
import { useCityStore } from '@/stores/city'
import { normalizeFileUrl } from '@/utils/fileUrl'

// 默认房源封面图（SVG Data URL，避免外部依赖）
const DEFAULT_COVER_IMAGE = 'data:image/svg+xml,' + encodeURIComponent(`
<svg xmlns="http://www.w3.org/2000/svg" width="400" height="260" viewBox="0 0 400 260">
  <rect fill="#f5f5f5" width="400" height="260"/>
  <g fill="#e0e0e0">
    <rect x="160" y="80" width="80" height="60" rx="4"/>
    <rect x="170" y="150" width="60" height="30" rx="2"/>
    <circle cx="200" cy="110" r="15" fill="#bdbdbd"/>
    <path d="M180 95 L220 95 L200 75 Z" fill="#bdbdbd"/>
  </g>
  <text x="200" y="200" text-anchor="middle" fill="#9e9e9e" font-size="14" font-family="system-ui">暂无图片</text>
</svg>
`)

// 默认推荐区封面图（小尺寸）
const DEFAULT_THUMB_IMAGE = 'data:image/svg+xml,' + encodeURIComponent(`
<svg xmlns="http://www.w3.org/2000/svg" width="200" height="150" viewBox="0 0 200 150">
  <rect fill="#f5f5f5" width="200" height="150"/>
  <rect x="70" y="40" width="60" height="45" rx="3" fill="#e0e0e0"/>
  <text x="100" y="110" text-anchor="middle" fill="#9e9e9e" font-size="12" font-family="system-ui">暂无图片</text>
</svg>
`)

export function useHomeData() {
  const router = useRouter()
  const userStore = useUserStore()
  const cityStore = useCityStore()

  const displayList = ref([])
  const loading = ref(false)
  const activeTab = ref('recommend')

  // 用户位置缓存
  const userLocation = ref(null)
  const locationLoading = ref(false)

  const recommendList = ref([])
  const recommendLoading = ref(false)
  const recommendTitle = computed(() => userStore.isLogin ? '最近浏览' : '猜你喜欢')

  const stats = ref([
    { value: '...', label: '真实房源' },
    { value: '...', label: '好评率' },
    { value: '...', label: '响应' }
  ])

  const hotAreas = ref([])
  const guideList = ref([])

  const currentCity = computed(() => cityStore.displayName || cityStore.currentCity)

  const buildLocationQuery = () => {
    const query = {}
    const city = cityStore.selection.cityName || cityStore.currentCity
    const cityAdcode = cityStore.selection.cityAdcode
    const district = cityStore.selection.districtName
    const districtAdcode = cityStore.selection.districtAdcode

    if (city) query.city = city
    if (cityAdcode) query.cityAdcode = cityAdcode
    if (district) query.area = district
    if (districtAdcode) query.areaAdcode = districtAdcode

    return query
  }

  const buildHouseListParams = () => {
    const params = {}
    if (cityStore.selection.cityAdcode) {
      params.cityAdcode = cityStore.selection.cityAdcode
    }
    if (cityStore.selection.districtAdcode) {
      params.districtAdcode = cityStore.selection.districtAdcode
    }
    return params
  }

  const buildCityQuery = () => {
    return buildLocationQuery()
  }

  const resolveCoverImage = (rawUrl, fallback) => {
    return normalizeFileUrl(rawUrl) || fallback
  }

  const fetchHouses = async (params = {}) => {
    loading.value = true
    try {
      const res = await getHouseList({
        pageSize: 5,
        ...buildHouseListParams(),
        ...params
      })

      const list = res.data?.list || []

      const mappedList = list.map(item => ({
        id: item.id,
        title: item.title,
        coverImage: resolveCoverImage(item.coverUrl, DEFAULT_COVER_IMAGE),
        monthlyRent: item.rent,
        roomType: `${item.roomNum}室${item.hallNum}厅`,
        area: item.area,
        // 使用后端返回的楼层信息，格式化为 "X/Y层"
        floor: item.floor && item.totalFloor ? `${item.floor}/${item.totalFloor}层` : (item.floor ? `${item.floor}层` : ''),
        district: item.district,
        // 使用后端返回的标签，不再前端生成伪数据
        tags: item.tags || [],
        // 基于浏览量生成热门标签（运营策略）
        badge: item.viewCount > 100 ? '热门' : '',
        isFavorite: false
      }))

      // 先渲染列表，不阻塞
      displayList.value = mappedList

      // 异步补全收藏状态（不阻塞首屏渲染）
      if (userStore.isLogin && mappedList.length > 0) {
        const houseIds = mappedList.map(item => item.id)
        batchGetFavoriteStatus(houseIds, {
          skipAuthRedirect: true,
          skipAuthClear: true,
          skipAuthToast: true
        })
          .then(statusRes => {
            const statusMap = statusRes.data || {}
            // 直接更新 displayList 中的项
            displayList.value.forEach(item => {
              item.isFavorite = statusMap[item.id] === true
            })
          })
          .catch(err => {
            console.error('Failed to batch fetch favorite statuses', err)
          })
      }
    } catch (error) {
      console.error(error)
    } finally {
      loading.value = false
    }
  }

  const switchTab = async (key) => {
    activeTab.value = key

    // 附近模式：使用地理位置排序
    if (key === 'nearby') {
      await fetchNearbyHouses()
      return
    }

    let params = { ...buildHouseListParams() }
    if (key === 'new') {
      params.sort = 'createTime'
      params.order = 'desc'
    }
    fetchHouses(params)
  }

  /**
   * 获取用户地理位置
   * @returns {Promise<{longitude: number, latitude: number} | null>}
   */
  const getUserLocation = () => {
    return new Promise((resolve) => {
      if (!navigator.geolocation) {
        console.warn('浏览器不支持地理位置')
        resolve(null)
        return
      }

      locationLoading.value = true
      navigator.geolocation.getCurrentPosition(
        (position) => {
          locationLoading.value = false
          resolve({
            longitude: position.coords.longitude,
            latitude: position.coords.latitude
          })
        },
        (error) => {
          locationLoading.value = false
          let message = '获取位置失败'
          switch (error.code) {
            case error.PERMISSION_DENIED:
              message = '您拒绝了位置授权'
              break
            case error.POSITION_UNAVAILABLE:
              message = '位置信息不可用'
              break
            case error.TIMEOUT:
              message = '获取位置超时'
              break
          }
          showToast({ message, position: 'top' })
          resolve(null)
        },
        {
          enableHighAccuracy: false, // 不需要高精度
          timeout: 5000,
          maximumAge: 300000 // 缓存5分钟
        }
      )
    })
  }

  /**
   * 获取附近房源
   */
  const fetchNearbyHouses = async () => {
    loading.value = true

    try {
      // 1. 获取用户位置
      let location = userLocation.value
      if (!location) {
        location = await getUserLocation()
        if (location) {
          userLocation.value = location // 缓存位置
        }
      }

      // 2. 如果没有位置，回退到普通列表
      if (!location) {
        showToast({ message: '无法获取您的位置，显示推荐房源', position: 'top' })
        await fetchHouses(buildHouseListParams())
        return
      }

      // 3. 调用附近房源接口
      const params = {
        longitude: location.longitude,
        latitude: location.latitude,
        radius: 5, // 5公里范围
        limit: 5
      }
      Object.assign(params, buildHouseListParams())

      const res = await getNearbyHouses(params)
      const list = res.data || []

      const mappedList = list.map(item => ({
        id: item.id,
        title: item.title,
        coverImage: resolveCoverImage(item.coverUrl, DEFAULT_COVER_IMAGE),
        monthlyRent: item.rent,
        roomType: `${item.roomNum}室${item.hallNum}厅`,
        area: item.area,
        floor: item.floor && item.totalFloor ? `${item.floor}/${item.totalFloor}层` : (item.floor ? `${item.floor}层` : ''),
        district: item.district,
        tags: item.tags || [],
        badge: item.viewCount > 100 ? '热门' : '',
        distance: item.distance, // 距离（公里）
        isFavorite: false
      }))

      // 先渲染列表
      displayList.value = mappedList

      // 异步补全收藏状态
      if (userStore.isLogin && mappedList.length > 0) {
        const houseIds = mappedList.map(item => item.id)
        batchGetFavoriteStatus(houseIds, {
          skipAuthRedirect: true,
          skipAuthClear: true,
          skipAuthToast: true
        })
          .then(statusRes => {
            const statusMap = statusRes.data || {}
            displayList.value.forEach(item => {
              item.isFavorite = statusMap[item.id] === true
            })
          })
          .catch(err => {
            console.error('Failed to batch fetch favorite statuses', err)
          })
      }
    } catch (error) {
      console.error('获取附近房源失败:', error)
      showToast({ message: '获取附近房源失败', position: 'top' })
    } finally {
      loading.value = false
    }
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

  const fetchRecommend = async () => {
    recommendLoading.value = true
    try {
      if (userStore.isLogin) {
        // 登录态：获取最近浏览记录
        const res = await getHistoryPage(
          { pageNo: 1, pageSize: 6 },
          {
            skipAuthRedirect: true,
            skipAuthClear: true,
            skipAuthToast: true
          }
        )
        const records = res.data?.records || []
        recommendList.value = records.map(item => ({
          id: item.houseId,
          title: item.title,
          coverImage: resolveCoverImage(item.coverUrl, DEFAULT_THUMB_IMAGE),
          monthlyRent: item.rent,
          roomType: item.roomNum && item.hallNum ? `${item.roomNum}室${item.hallNum}厅` : '',
          area: item.area || ''
        }))
      } else {
        const excludeIds = new Set(displayList.value.map(item => item.id))
        const fallbackList = displayList.value.slice(0, 6)
        const res = await getHouseList({
          pageSize: Math.max(displayList.value.length + 6, 10),
          ...buildHouseListParams()
        })
        const records = (res.data?.list || []).filter(item => !excludeIds.has(item.id)).slice(0, 6)
        const sourceList = records.length > 0 ? records : fallbackList

        recommendList.value = sourceList.map(item => ({
          id: item.houseId || item.id,
          title: item.title,
          coverImage: item.coverImage || resolveCoverImage(item.coverUrl, DEFAULT_THUMB_IMAGE),
          monthlyRent: item.monthlyRent || item.rent,
          roomType: item.roomType || `${item.roomNum}室${item.hallNum}厅`,
          area: item.area || ''
        }))
      }
    } catch (error) {
      console.error('获取推荐数据失败:', error)
    } finally {
      recommendLoading.value = false
    }
  }

  const fetchHomeStats = async () => {
    try {
      const res = await getHomeStats()
      const data = res.data
      if (data) {
        stats.value = [
          { value: data.houseCountText || '0+', label: '真实房源' },
          { value: data.goodRateText || '98%', label: '好评率' },
          { value: data.avgResponseText || '24h', label: '响应' }
        ]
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
      stats.value = [
        { value: '50000+', label: '真实房源' },
        { value: '98%', label: '好评率' },
        { value: '24h', label: '响应' }
      ]
    }
  }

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
      guideList.value = [
        { id: 'contract_tips', title: '签约前必看：租房合同注意事项' },
        { id: 'rent_reference', title: '北京各区租金水平参考' },
        { id: 'fake_house_tips', title: '如何识别虚假房源信息' }
      ]
    }
  }

  return {
    // State
    displayList,
    loading,
    activeTab,
    recommendList,
    recommendLoading,
    recommendTitle,
    stats,
    hotAreas,
    guideList,
    currentCity,
    userLocation,
    locationLoading,

    // Methods
    buildCityQuery,
    fetchHouses,
    switchTab,
    fetchNearbyHouses,
    getUserLocation,
    toggleFavorite,
    fetchRecommend,
    fetchHomeStats,
    fetchGuideList
  }
}
