<template>
  <div class="layout-container" :class="{ 'sidebar-collapsed': appStore.sidebarCollapsed }">
    <!-- 侧边栏 -->
    <Sidebar class="sidebar-container" :class="{ 'is-collapsed': appStore.sidebarCollapsed }" />
    
    <!-- 主体区域 -->
    <div class="main-container">
      <!-- 顶部导航 -->
      <div class="fixed-header">
        <Navbar />
        <TagsView />
      </div>
      
      <!-- 内容区域 -->
      <AppMain />
    </div>
  </div>
</template>

<script setup>
import { useAppStore } from '@/stores/app'
import Sidebar from './components/Sidebar.vue'
import Navbar from './components/Navbar.vue'
import TagsView from './components/TagsView.vue'
import AppMain from './components/AppMain.vue'

const appStore = useAppStore()
</script>

<style lang="scss" scoped>
.layout-container {
  display: flex;
  height: 100%;
  width: 100%;

  .sidebar-container {
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    z-index: 1001;
    transition: width 0.28s;
  }

  .main-container {
    flex: 1;
    display: flex;
    flex-direction: column;
    margin-left: $sidebar-width;
    min-height: 100%;
    transition: margin-left 0.28s;
    background-color: #f0f2f5;
    
    .dark & {
      background-color: #0a0a0a;
    }

    .fixed-header {
      position: fixed;
      top: 0;
      right: 0;
      left: $sidebar-width;
      z-index: 1000;
      transition: left 0.28s;
    }
  }

  &.sidebar-collapsed {
    .main-container {
      margin-left: $sidebar-collapsed-width;

      .fixed-header {
        left: $sidebar-collapsed-width;
      }
    }
  }
}
</style>
