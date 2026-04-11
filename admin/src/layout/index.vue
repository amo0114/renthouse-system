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
  height: 100vh;
  width: 100vw;
  overflow: hidden;

  .sidebar-container {
    flex-shrink: 0;
    z-index: 1001;
    transition: width 0.3s cubic-bezier(0.2, 0, 0, 1);
  }

  .main-container {
    flex: 1;
    display: flex;
    flex-direction: column;
    min-width: 0; // 防止 flex 子项被撑开
    background-color: var(--el-bg-color-page);
    position: relative;
    height: 100vh;
    
    .fixed-header {
      flex-shrink: 0;
      z-index: 1000;
      backdrop-filter: blur(20px);
      -webkit-backdrop-filter: blur(20px);
      background-color: var(--bg-panel);
    }
  }
}
</style>
