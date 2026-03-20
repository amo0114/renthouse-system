import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showSuccessToast, showFailToast } from 'vant'
import { getHouseList, getHomeStats, getDictList } from '@/api/house'
import { getHistoryPage } from '@/api/history'
import { addFavorite, removeFavorite, batchGetFavoriteStatus } from '@/api/favorite'
import { useUserStore } from '@/stores/user'
import { useCityStore } from '@/stores/city'

export function useHomeData() {
  const router = useRouter()
  const userStore = useUserStore()
  const cityStore = useCityStore()

  const displayList = ref([])
  const loading = ref(false)
  const activeTab = ref('recommend')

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

  const buildCityQuery = () => {
    const city = cityStore.selection.cityName || cityStore.currentCity
    const district = cityStore.selection.districtName
    const query = {}
    if (city) query.city = city
    if (district) query.area = district
    return query
  }

  const fetchHouses = async (params = {}) => {
    loading.value = true
    try {
      const res = await getHouseList({
        pageSize: 5,
        ...params
      })

      const list = res.data?.list || []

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
        badge: item.id % 2 === 0 ? '热推' : '',
        isFavorite: false
      }))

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

  const fetchRecommend = async () => {
    recommendLoading.value = true
    try {
      if (userStore.isLogin) {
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

    // Methods
    buildCityQuery,
    fetchHouses,
    switchTab,
    toggleFavorite,
    fetchRecommend,
    fetchHomeStats,
    fetchGuideList
  }
}
