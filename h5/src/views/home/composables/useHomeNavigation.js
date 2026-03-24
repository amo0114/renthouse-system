import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { useUserStore } from '@/stores/user'
import { useMessageStore } from '@/stores/message'

export function useHomeNavigation() {
  const router = useRouter()
  const userStore = useUserStore()
  const messageStore = useMessageStore()

  const goMessage = () => router.push('/message')

  const goHouseDetail = (id) => router.push(`/house/${id}`)

  const goSelectCity = () => router.push('/city/select')

  const goAreaList = () => showToast({ message: '更多商圈功能开发中', icon: 'apps-o' })

  const goGuideDetail = (id) => {
    if (!id) {
      showToast({ message: '须知内容不存在', icon: 'warning-o' })
      return
    }
    router.push(`/guide/${encodeURIComponent(id)}`)
  }

  const handleNavClick = (nav) => {
    switch (nav.id) {
      case 1: // 整租
        router.push({ path: '/house', query: { rentType: '1' } })
        break
      case 2: // 合租
        router.push({ path: '/house', query: { rentType: '2' } })
        break
      case 3: // 地图 - 暂未上线
        showToast({ message: '地图找房功能即将上线', icon: 'location-o' })
        break
      case 4: // 出租
        router.push('/landlord/publish')
        break
      default:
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

  const goRecommendMore = () => {
    if (userStore.isLogin) {
      router.push('/user/history')
    } else {
      router.push('/house')
    }
  }

  return {
    messageStore,
    goMessage,
    goHouseDetail,
    goSelectCity,
    goAreaList,
    goGuideDetail,
    handleNavClick,
    handleBannerClick,
    goRecommendMore
  }
}
