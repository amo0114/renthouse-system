<template>
  <router-view v-slot="{ Component }">
    <keep-alive :include="keepAliveList">
      <component :is="Component" />
    </keep-alive>
  </router-view>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { initWebSocket, closeWebSocket } from '@/utils/websocket'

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
