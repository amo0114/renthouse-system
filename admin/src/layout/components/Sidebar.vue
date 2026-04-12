<template>
  <div class="sidebar-container" :class="{ 'is-collapsed': appStore.sidebarCollapsed }">
    <!-- Logo -->
    <div class="sidebar-logo">
      <router-link to="/">
        <template v-if="!appStore.sidebarCollapsed">
          <span class="logo-title">MoYuan</span>
          <span class="logo-badge">ADMIN</span>
        </template>
        <span v-else class="logo-mark">M</span>
      </router-link>
    </div>
    
    <!-- 菜单 -->
    <el-scrollbar>
      <el-menu
        :default-active="activeMenu"
        :collapse="appStore.sidebarCollapsed"
        :collapse-transition="false"
        unique-opened
        router
      >
        <template v-for="route in routes" :key="route.path">
          <SidebarItem 
            v-if="!route.meta?.hidden"
            :item="route"
            :base-path="route.path"
          />
        </template>
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { asyncRoutes } from '@/router'
import SidebarItem from './SidebarItem.vue'

const route = useRoute()
const appStore = useAppStore()

// 路由列表
const routes = computed(() => asyncRoutes)

// 当前激活的菜单
const activeMenu = computed(() => {
  const { meta, path } = route
  if (meta?.activeMenu) {
    return meta.activeMenu
  }
  return path
})
</script>
