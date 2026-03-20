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
