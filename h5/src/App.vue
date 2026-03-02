<template>
  <router-view v-slot="{ Component }">
    <keep-alive :include="keepAliveList">
      <component :is="Component" />
    </keep-alive>
  </router-view>
</template>

<script setup>
import { ref } from 'vue'

const keepAliveList = ref(['Home', 'HouseList'])
</script>

<style lang="scss">
#app {
  height: 100%;
}
</style>
