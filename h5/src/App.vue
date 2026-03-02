<template>
  <router-view v-slot="{ Component }">
    <keep-alive :include="keepAliveList">
      <component :is="Component" />
    </keep-alive>
  </router-view>

  <!-- AI 智能助手悬浮球（全局） -->
  <AiFab />
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { initWebSocket, closeWebSocket } from '@/utils/websocket'
import AiFab from '@/components/AiAssistant/AiFab.vue'

const keepAliveList = ref(['Home', 'HouseList'])

onMounted(() => {
  initWebSocket()
})

onUnmounted(() => {
  closeWebSocket()
})
</script>

<style lang="scss">
#app {
  height: 100%;
}
</style>
