<template>
  <div class="user-page">
    <!-- 用户信息卡片 -->
    <div class="user-header-card" @click="handleUserClick">
      <div class="user-info">
        <div class="avatar-wrapper">
          <van-image 
            round 
            width="60" 
            height="60" 
            :src="userAvatar" 
            fit="cover"
          />
        </div>
        <div class="info-content">
          <div class="name-row">
            <h2 class="name">{{ isLogin ? userName : '点击登录' }}</h2>
            <van-tag v-if="isLogin" round class="role-tag">
              {{ roleName }}
            </van-tag>
          </div>
          <p class="desc">{{ isLogin ? '欢迎回来' : '登录享受更多权益' }}</p>
        </div>
      </div>
      <van-icon 
        :name="isLogin ? 'setting-o' : 'arrow'" 
        size="20" 
        color="#c0c0c0" 
        @click.stop="isLogin && goSettings()" 
      />
    </div>

    <!-- 核心功能入口 -->
    <div class="dashboard-card" v-if="isLogin">
      <div 
        class="grid-item" 
        v-for="item in dashboardItems" 
        :key="item.name" 
        @click="goPage(item.path)"
      >
        <div 
          class="icon-box" 
          :style="{ background: item.bgColor, color: item.color }"
        >
          <van-icon :name="item.icon" />
        </div>
        <span>{{ item.name }}</span>
      </div>
    </div>

    <!-- 常用功能菜单 -->
    <div class="menu-group">
      <van-cell-group inset>
        <van-cell 
          title="我的收藏" 
          icon="star-o" 
          is-link 
          @click="goPage('/user/collection')" 
        />
        <van-cell 
          title="浏览历史" 
          icon="clock-o" 
          is-link 
          @click="goPage('/user/history')" 
        />
        <van-cell 
          title="消息通知" 
          icon="bell" 
          is-link 
          @click="goPage('/user/message')" 
        >
          <template #title>
            <div class="cell-title">
              <span>消息通知</span>
              <van-badge v-if="messageStore.sysUnread > 0" dot />
            </div>
          </template>
        </van-cell>
      </van-cell-group>
    </div>

    <!-- 房东专属功能 -->
    <div class="menu-group" v-if="isLandlord">
      <div class="group-title">房东服务</div>
      <van-cell-group inset>
        <van-cell 
          title="我的房源" 
          icon="wap-home-o" 
          is-link 
          @click="goPage('/landlord/houses')" 
        />
        <van-cell 
          title="发布房源" 
          icon="add-o" 
          is-link 
          @click="goPage('/landlord/publish')" 
        />
        <van-cell 
          title="预约管理" 
          icon="calendar-o" 
          is-link 
          @click="goPage('/landlord/appointments')" 
        />
        <van-cell 
          title="报修处理" 
          icon="service-o" 
          is-link 
          @click="goPage('/repair/list?view=landlord')" 
        />
        <van-cell
          title="收入统计"
          icon="chart-trending-o"
          is-link
          @click="goPage('/bill/income')"
        />
      </van-cell-group>
    </div>

    <!-- 系统服务 -->
    <div class="menu-group">
      <van-cell-group inset>
        <van-cell title="帮助中心" icon="question-o" is-link @click="goPage('/user/help')" />
        <van-cell title="关于我们" icon="info-o" is-link @click="goPage('/user/about')" />
        <van-cell title="意见反馈" icon="comment-o" is-link @click="goPage('/user/feedback')" />
      </van-cell-group>
    </div>

    <!-- 退出登录 -->
    <div class="logout-area" v-if="isLogin">
      <van-button class="logout-btn" block @click="handleLogout">
        退出登录
      </van-button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showConfirmDialog, showToast, showLoadingToast } from 'vant'
import { useUserStore } from '@/stores/user'
import { useMessageStore } from '@/stores/message'

const router = useRouter()
const userStore = useUserStore()
const messageStore = useMessageStore()

// 计算属性
const isLogin = computed(() => userStore.isLogin)
const userName = computed(() => userStore.userName || '用户')
const isLandlord = computed(() => userStore.isLandlord)
const userAvatar = computed(() => 
  userStore.userInfo?.avatar || 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'
)

const roleName = computed(() => {
  if (userStore.userInfo?.roleName) return userStore.userInfo.roleName
  const role = userStore.userRole
  if (role === 2) return '房东'
  if (role === 3) return '租客'
  if (role === 1) return '管理员'
  return '用户'
})

// 仪表盘配置
const dashboardItems = computed(() => {
  const items = [
    {
      name: '我的租住',
      icon: 'wap-home-o',
      path: '/user/myRent',
      color: '#e91e63',
      bgColor: 'rgba(233, 30, 99, 0.1)'
    },
    {
      name: '我的合同',
      icon: 'orders-o',
      path: '/user/agreements',
      color: '#3b82f6',
      bgColor: 'rgba(59, 130, 246, 0.1)'
    },
    {
      name: '我的预约',
      icon: 'calendar-o',
      path: '/user/appointments',
      color: '#10b981',
      bgColor: 'rgba(16, 185, 129, 0.1)'
    },
    {
      name: '我的账单',
      icon: 'bill-o',
      path: '/bill/list',
      color: '#f59e0b',
      bgColor: 'rgba(245, 158, 11, 0.1)'
    },
    {
      name: '我的报修',
      icon: 'service-o',
      path: '/repair/list?view=my',
      color: '#8b5cf6',
      bgColor: 'rgba(139, 92, 246, 0.1)'
    },
  ]

  if (isLandlord.value) {
    items.splice(3, 0, {
      name: '收款明细',
      icon: 'gold-coin-o',
      path: '/bill/receipt',
      color: '#ef4444',
      bgColor: 'rgba(239, 68, 68, 0.1)'
    })
  }

  return items
})

// 生命周期
onMounted(() => {
  if (isLogin.value) {
    userStore.getUserInfo().catch(() => {})
    messageStore.fetchUnreadCount()
  }
})

// 方法
const handleUserClick = () => {
  if (!isLogin.value) {
    router.push('/login')
  }
}

const goSettings = () => {
  router.push('/user/settings')
}

const goPage = (path) => {
  if (!isLogin.value) {
    router.push('/login')
    return
  }
  router.push(path)
}

const handleLogout = async () => {
  try {
    await showConfirmDialog({
      title: '提示',
      message: '确定要退出登录吗？',
      confirmButtonColor: '#16a085',
    })
    
    const loadingToast = showLoadingToast({
      message: '退出中...',
      forbidClick: true,
      duration: 0
    })

    try {
      await userStore.logout()
    } finally {
      loadingToast.close()
    }
    
    showToast('已退出登录')
    router.replace('/home')
  } catch (error) {
    if (error !== 'cancel') {
      console.error(error)
    }
  }
}
</script>

<style lang="scss" scoped>
// 使用全局变量
$primary: $primary-color;
$primary-light: $primary-color-bg;

// 文字颜色
$text-primary: $text-color;
$text-secondary: $text-color-secondary;
$text-tertiary: $text-color-placeholder;

// 背景色
$bg-page: $background-color;
$bg-card: $background-color-light;

// 页面容器
.user-page {
  min-height: 100vh;
  background: $bg-page;
  padding: 12px 0;
  padding-bottom: env(safe-area-inset-bottom);
  overflow-x: hidden;
}

// 用户信息卡片
.user-header-card {
  margin: 0 16px;
  background: $bg-card;
  border-radius: 12px;
  padding: 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.03);
  transition: transform 0.15s ease;
  touch-action: manipulation;

  &:active {
    transform: scale(0.99);
  }

  .user-info {
    display: flex;
    align-items: center;
    gap: 14px;

    .avatar-wrapper {
      padding: 2px;
      background: linear-gradient(135deg, $primary, #1abc9c);
      border-radius: 50%;
      flex-shrink: 0;

      :deep(.van-image) {
        display: block;
        border: 2px solid #fff;
      }
    }

    .info-content {
      .name-row {
        display: flex;
        align-items: center;
        gap: 8px;
        flex-wrap: wrap;

        .name {
          font-size: 18px;
          font-weight: 600;
          color: $text-primary;
          margin: 0;
        }

        .role-tag {
          background: $primary-light;
          color: $primary;
          border: none;
          font-size: 11px;
          padding: 2px 8px;
          font-weight: 500;
        }
      }

      .desc {
        margin: 4px 0 0;
        font-size: 13px;
        color: $text-tertiary;
      }
    }
  }
}

// 仪表盘
.dashboard-card {
  display: flex;
  flex-wrap: wrap;
  margin: 12px 16px;
  padding: 18px 0 6px; // 底部padding减小，因为item有margin
  background: $bg-card;
  border-radius: 12px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.03);

  .grid-item {
    width: 25%; // 一排四个
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px; //行间距
    touch-action: manipulation;
    transition: opacity 0.15s ease;

    &:active {
      opacity: 0.7;
    }

    .icon-box {
      width: 44px;
      height: 44px;
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 20px;
    }

    span {
      font-size: 12px;
      color: $text-primary;
      font-weight: 500;
    }
  }
}

// 菜单组
.menu-group {
  margin-top: 12px;

  .group-title {
    padding: 12px 24px 8px;
    font-size: 13px;
    color: $text-tertiary;
    font-weight: 500;
  }

  :deep(.van-cell-group--inset) {
    margin: 0 16px;
    border-radius: 12px;
    overflow: hidden;
  }

  :deep(.van-cell) {
    padding: 14px 16px;
    align-items: center;

    .van-cell__left-icon {
      font-size: 18px;
      color: $text-secondary;
      margin-right: 10px;
    }

    .van-cell__title {
      font-size: 14px;
      color: $text-primary;
    }

    .van-cell__right-icon {
      color: #c8c8c8;
    }

    &::after {
      left: 52px;
      right: 16px;
    }
  }
}

// 退出登录
.logout-area {
  margin: 24px 16px 0;

  .logout-btn {
    height: 44px;
    border-radius: 10px;
    font-size: 15px;
    font-weight: 500;
    color: $text-secondary;
    background: $bg-card;
    border: none;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.03);
    transition: all 0.15s ease;

    &:active {
      background: #f0f0f0;
      color: #ff6b6b;
    }
  }
}

.cell-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

// TabBar 样式优化
:deep(.van-tabbar) {
  box-shadow: 0 -1px 4px rgba(0, 0, 0, 0.03);
}
</style>
