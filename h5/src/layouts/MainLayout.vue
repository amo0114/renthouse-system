<template>
  <div class="main-layout">
    <!-- 页面内容插槽 -->
    <div class="main-content">
      <slot />
    </div>

    <!-- 底部导航栏 -->
    <van-tabbar
      v-model="activeTab"
      fixed
      route
      placeholder
      safe-area-inset-bottom
      active-color="#16a085"
      inactive-color="#999"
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
import { useRoute } from 'vue-router'
import { useMessageStore } from '@/stores/message'

defineOptions({
  name: 'MainLayout'
})

const route = useRoute()
const messageStore = useMessageStore()

// 当前激活的标签页索引
const activeTab = ref(0)

// 消息未读数
const chatUnread = computed(() => messageStore.chatUnread || 0)

// 根据路由设置激活标签
const setActiveTabByRoute = () => {
  const path = route.path
  if (path.startsWith('/home')) {
    activeTab.value = 0
  } else if (path.startsWith('/house')) {
    activeTab.value = 1
  } else if (path.startsWith('/message')) {
    activeTab.value = 2
  } else if (path.startsWith('/user')) {
    activeTab.value = 3
  }
}

onMounted(() => {
  setActiveTabByRoute()
  messageStore.fetchUnreadCount()
})
</script>

<style lang="scss" scoped>
.main-layout {
  min-height: 100vh;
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
