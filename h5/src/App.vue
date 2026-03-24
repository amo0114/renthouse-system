<template>
  <router-view v-slot="{ Component }">
    <keep-alive :include="keepAliveList">
      <component :is="Component" />
    </keep-alive>
  </router-view>

  <!-- AI 智能助手悬浮球（全局，异步加载优化首屏） -->
  <LazyAiFab />
</template>

<script setup>
import { ref, onMounted, onUnmounted, defineAsyncComponent } from 'vue'
import { initWebSocket, closeWebSocket } from '@/utils/websocket'
import { initViewportHeight, destroyViewportHeight } from '@/utils/viewport'
import { useMessageStore } from '@/stores/message'
import { getToken } from '@/utils/auth'

// AI 组件异步加载，优化首屏性能
const LazyAiFab = defineAsyncComponent(() =>
  import('@/components/AiAssistant/AiFab.vue')
)

// 顶层 router-view 实际承载的是 MainLayout；缓存它才能保住内部 Home/HouseList 的状态。
const keepAliveList = ref(['MainLayout'])
const messageStore = useMessageStore()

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
