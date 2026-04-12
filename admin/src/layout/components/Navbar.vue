<template>
  <div class="navbar">
    <div class="left-menu">
      <div class="hamburger-container" @click="appStore.toggleSidebar">
        <el-icon :size="18">
          <Fold v-if="!appStore.sidebarCollapsed" />
          <Expand v-else />
        </el-icon>
      </div>
      <Breadcrumb class="breadcrumb-container" />
    </div>
    
    <div class="right-menu">
      <div class="right-menu-item" @click="toggleFullScreen">
        <el-tooltip content="全屏" placement="bottom">
          <el-icon :size="16"><FullScreen /></el-icon>
        </el-tooltip>
      </div>
      
      <div class="right-menu-item" @click="appStore.toggleDark()">
        <el-tooltip :content="appStore.isDark ? '浅色模式' : '深色模式'" placement="bottom">
          <el-icon :size="16">
            <Moon v-if="appStore.isDark" />
            <Sunny v-else />
          </el-icon>
        </el-tooltip>
      </div>
      
      <el-dropdown class="avatar-container" trigger="click">
        <div class="avatar-wrapper">
          <el-avatar :size="24" :src="userStore.avatar">
            {{ userStore.userName?.charAt(0) || 'U' }}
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

function toggleFullScreen() {
  if (!document.fullscreenElement) document.documentElement.requestFullscreen()
  else document.exitFullscreen()
}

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
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background-color: var(--bg-panel);
  padding: 0 16px;
  border-bottom: 1px solid var(--border-subtle);

  .left-menu {
    display: flex;
    align-items: center;

    .hamburger-container {
      cursor: pointer;
      width: 32px;
      height: 32px;
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: var(--radius-tag);
      color: var(--text-secondary);
      transition: background-color var(--anim-hover), color var(--anim-hover);

      &:hover {
        background-color: var(--bg-base);
        color: var(--text-primary);
      }
    }

    .breadcrumb-container {
      margin-left: 12px;
    }
  }

  .right-menu {
    display: flex;
    align-items: center;
    gap: 8px;

    .right-menu-item {
      width: 32px;
      height: 32px;
      display: flex;
      align-items: center;
      justify-content: center;
      cursor: pointer;
      border-radius: var(--radius-tag);
      color: var(--text-secondary);
      transition: background-color var(--anim-hover), color var(--anim-hover);

      &:hover {
        background-color: var(--bg-base);
        color: var(--text-primary);
      }
    }

    .avatar-container {
      cursor: pointer;
      height: 32px;
      padding: 0 8px;
      border-radius: var(--radius-tag);
      display: flex;
      align-items: center;
      transition: background-color var(--anim-hover);

      &:hover {
        background-color: var(--bg-base);
      }

      .avatar-wrapper {
        display: flex;
        align-items: center;

        .user-name {
          margin-left: 8px;
          font-size: 13px;
          font-weight: 500;
          color: var(--text-primary);
        }
        
        .el-icon--right {
          margin-left: 4px;
          color: var(--text-secondary);
        }
      }
    }
  }
}
</style>
