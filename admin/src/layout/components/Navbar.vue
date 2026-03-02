<template>
  <div class="navbar">
    <!-- 左侧 -->
    <div class="left-menu">
      <!-- 折叠按钮 -->
      <div class="hamburger-container" @click="appStore.toggleSidebar">
        <el-icon :size="20">
          <Fold v-if="!appStore.sidebarCollapsed" />
          <Expand v-else />
        </el-icon>
      </div>
      
      <!-- 面包屑 -->
      <Breadcrumb class="breadcrumb-container" />
    </div>
    
    <!-- 右侧 -->
    <div class="right-menu">
      <!-- 全屏 -->
      <div class="right-menu-item" @click="toggleFullScreen">
        <el-tooltip content="全屏" placement="bottom">
          <el-icon :size="18">
            <FullScreen />
          </el-icon>
        </el-tooltip>
      </div>
      
      <!-- 暗黑模式 -->
      <div class="right-menu-item" @click="appStore.toggleDark()">
        <el-tooltip :content="appStore.isDark ? '浅色模式' : '深色模式'" placement="bottom">
          <el-icon :size="18">
            <Moon v-if="appStore.isDark" />
            <Sunny v-else />
          </el-icon>
        </el-tooltip>
      </div>
      
      <!-- 用户信息 -->
      <el-dropdown class="avatar-container" trigger="click">
        <div class="avatar-wrapper">
          <el-avatar :size="30" :src="userStore.avatar">
            {{ userStore.userName.charAt(0) }}
          </el-avatar>
          <span class="user-name">{{ userStore.userName }}</span>
          <el-icon class="el-icon--right"><ArrowDown /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="router.push('/')">
              <el-icon><House /></el-icon>首页
            </el-dropdown-item>
            <el-dropdown-item divided @click="handleLogout">
              <el-icon><SwitchButton /></el-icon>退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useAppStore } from '@/stores/app'
import { useUserStore } from '@/stores/user'
import Breadcrumb from './Breadcrumb.vue'
import { 
  Fold, Expand, FullScreen, Moon, Sunny, 
  ArrowDown, House, SwitchButton 
} from '@element-plus/icons-vue'

const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()

// 全屏切换
function toggleFullScreen() {
  if (!document.fullscreenElement) {
    document.documentElement.requestFullscreen()
  } else {
    document.exitFullscreen()
  }
}

// 退出登录
function handleLogout() {
  ElMessageBox.confirm('确定要退出登录吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    userStore.logoutAction()
  })
}
</script>

<style lang="scss" scoped>
.navbar {
  height: $navbar-height;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background-color: var(--navbar-bg-color);
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.08);
  padding: 0 15px;

  .left-menu {
    display: flex;
    align-items: center;

    .hamburger-container {
      cursor: pointer;
      padding: 0 15px;
      height: $navbar-height;
      display: flex;
      align-items: center;

      &:hover {
        background-color: rgba(0, 0, 0, 0.04);
      }
    }

    .breadcrumb-container {
      margin-left: 15px;
    }
  }

  .right-menu {
    display: flex;
    align-items: center;

    .right-menu-item {
      padding: 0 12px;
      height: $navbar-height;
      cursor: pointer;
      display: flex;
      align-items: center;

      &:hover {
        background-color: rgba(0, 0, 0, 0.04);
      }
    }

    .avatar-container {
      cursor: pointer;
      margin-left: 10px;

      .avatar-wrapper {
        display: flex;
        align-items: center;

        .user-name {
          margin-left: 8px;
          font-size: 14px;
        }
      }
    }
  }
}
</style>
