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

// AI 组件异步加载，优化首屏性能
const LazyAiFab = defineAsyncComponent(() =>
  import('@/components/AiAssistant/AiFab.vue')
)

const keepAliveList = ref(['Home', 'HouseList'])

onMounted(() => {
  initWebSocket()
  initViewportHeight()
})

onUnmounted(() => {
  closeWebSocket()
  destroyViewportHeight()
})
</script>

<style lang="scss">
#app {
  height: 100%;
}
</style>
