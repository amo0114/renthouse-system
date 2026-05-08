<template>
  <router-view v-slot="{ Component }">
    <keep-alive :include="keepAliveList">
      <component :is="Component" />
    </keep-alive>
  </router-view>

  <LazyAiFab v-if="showAiFab" />
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue'
import { useRoute } from 'vue-router'
import { initWebSocket, closeWebSocket } from '@/utils/websocket'
import { initViewportHeight, destroyViewportHeight } from '@/utils/viewport'
import { useMessageStore } from '@/stores/message'
import { getToken } from '@/utils/auth'
import { createRecoverableAsyncComponent } from '@/utils/runtimeRecovery'

// AI 组件异步加载，优化首屏性能
const LazyAiFab = createRecoverableAsyncComponent(
  () => import('@/components/AiAssistant/AiFab.vue'),
  { componentName: 'AiFab' }
)

// App 层 router-view 承载的是顶层路由组件，这里应缓存 MainLayout，
// 由 MainLayout 自己继续缓存 Home / HouseList 等子页面。
const keepAliveList = ref(['MainLayout'])
const messageStore = useMessageStore()
const route = useRoute()
const showAiFab = computed(() => route.matched.some(record => record.meta?.showAiFab))

// 前后台切换补偿刷新
const handleVisibilityChange = () => {
  if (document.visibilityState === 'visible') {
    const token = getToken()
    if (token) {
      // 强制刷新未读数，确保后台断连后数据校正
      messageStore.fetchUnreadCount(true)
    }
  }
}

onMounted(() => {
  initViewportHeight()

  // 延迟 WebSocket 连接，优先渲染首屏
  setTimeout(() => {
    initWebSocket()
  }, 1000)

  // 监听前后台切换
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onUnmounted(() => {
  closeWebSocket()
  destroyViewportHeight()
  document.removeEventListener('visibilitychange', handleVisibilityChange)
})
</script>

<style lang="scss">
#app {
  height: 100%;
}
</style>
