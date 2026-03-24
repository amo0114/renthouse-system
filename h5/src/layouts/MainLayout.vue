<template>
  <div class="main-layout">
    <!-- 页面内容插槽 -->
    <div class="main-content">
      <router-view v-slot="{ Component }">
        <keep-alive :include="keepAliveList">
          <component :is="Component" />
        </keep-alive>
      </router-view>
    </div>

    <!-- 底部导航栏 -->
    <van-tabbar
      fixed
      route
      placeholder
      safe-area-inset-bottom
      active-color="var(--primary-color)"
      inactive-color="var(--text-color-secondary)"
    >
      <van-tabbar-item icon="home-o" to="/home">首页</van-tabbar-item>
      <van-tabbar-item icon="search" to="/house">找房</van-tabbar-item>
      <van-tabbar-item
        icon="chat-o"
        to="/message"
        :badge="chatUnread > 0 ? chatUnread : ''"
      >消息</van-tabbar-item>
      <van-tabbar-item icon="user-o" to="/user">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useMessageStore } from '@/stores/message'

defineOptions({
  name: 'MainLayout'
})

const messageStore = useMessageStore()

// 需要缓存的页面
const keepAliveList = ref(['Home', 'HouseList'])

// 消息未读数
const chatUnread = computed(() => messageStore.chatUnread || 0)

onMounted(() => {
  // 仅在布局挂载完成后拉取未读数，避免在导航切换过程中引入额外路由副作用
  messageStore.fetchUnreadCount()
})
</script>

<style lang="scss" scoped>
.main-layout {
  min-height: 100vh;
  min-height: 100dvh;
  background: $background-color;
}

.main-content {
  // 为底部导航栏留出空间
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

// TabBar 样式优化
:deep(.van-tabbar) {
  box-shadow: 0 -1px 4px rgba(0, 0, 0, 0.03);
}
</style>
