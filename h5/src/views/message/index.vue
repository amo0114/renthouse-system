<template>
  <div class="message-page">
    <!-- 顶部导航 -->
    <van-nav-bar title="消息" fixed placeholder :border="false" />

    <!-- 消息列表 -->
    <div class="message-list">
      <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
        <van-list
          v-model:loading="loading"
          :finished="finished"
          finished-text="没有更多了"
          @load="onLoad"
        >
          <van-swipe-cell v-for="item in list" :key="item.id">
            <div class="chat-item" @click="toChat(item)">
              <div class="avatar-box">
                <van-image round :src="item.avatar" class="avatar" />
                <span v-if="item.unread" class="badge">{{ item.unread }}</span>
              </div>
              
              <div class="content-box">
                <div class="top-row">
                  <span class="name">{{ item.targetName }}</span>
                  <span class="time">{{ item.lastTime }}</span>
                </div>
                <div class="bottom-row">
                  <span class="message">{{ item.lastMessage }}</span>
                </div>
              </div>
            </div>
            <template #right>
              <van-button square text="删除" type="danger" class="delete-button" />
            </template>
          </van-swipe-cell>
        </van-list>
        
        <!-- 空状态 -->
        <van-empty v-if="finished && list.length === 0" description="暂无消息" />
      </van-pull-refresh>
    </div>

    <!-- 底部导航 -->
    <van-tabbar v-model="activeTabbar" fixed route placeholder active-color="#16a085" inactive-color="#999">
      <van-tabbar-item icon="home-o" to="/home">首页</van-tabbar-item>
      <van-tabbar-item icon="search" to="/house">找房</van-tabbar-item>
      <van-tabbar-item icon="chat-o" to="/message" badge="2">消息</van-tabbar-item>
      <van-tabbar-item icon="user-o" to="/user">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { getMessageList } from '@/api/message'

const router = useRouter()
const activeTabbar = ref(2) // 索引2对应“消息”
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)

const onLoad = async () => {
  try {
    const res = await getMessageList()
    if (refreshing.value) {
      list.value = []
      refreshing.value = false
    }
    
    // 这里简单处理，实际应追加数据
    if (list.value.length === 0) {
       list.value = res.data
    }
    
    loading.value = false
    finished.value = true // 模拟数据只有一页
  } catch (error) {
    loading.value = false
    finished.value = true
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  onLoad()
}

const toChat = (item) => {
  router.push({
    path: '/message/chat',
    query: {
      id: item.targetId,
      name: item.targetName
    }
  })
}
</script>

<style lang="scss" scoped>
$primary: #16a085;
$bg-page: #f7f8fa;
$border-color: #eee;

.message-page {
  min-height: 100vh;
  background: $bg-page;
  padding-bottom: 50px; // 底部导航栏高度
}

:deep(.van-nav-bar) {
  background-color: #fff;
  .van-nav-bar__title {
    font-weight: 600;
  }
}

.chat-item {
  display: flex;
  padding: 16px;
  background: #fff;
  border-bottom: 1px solid $border-color;
  transition: background-color 0.2s;

  &:active {
    background-color: #f9f9f9;
  }

  .avatar-box {
    position: relative;
    margin-right: 12px;
    
    .avatar {
      width: 48px;
      height: 48px;
      border: 1px solid $border-color;
    }

    .badge {
      position: absolute;
      top: -4px;
      right: -4px;
      min-width: 16px;
      height: 16px;
      line-height: 16px;
      text-align: center;
      background-color: #ee0a24;
      color: #fff;
      font-size: 10px;
      border-radius: 8px;
      padding: 0 4px;
      border: 1px solid #fff;
    }
  }

  .content-box {
    flex: 1;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding: 2px 0;
    overflow: hidden;

    .top-row {
      display: flex;
      justify-content: space-between;
      align-items: center;

      .name {
        font-size: 16px;
        font-weight: 500;
        color: #333;
      }

      .time {
        font-size: 12px;
        color: #999;
      }
    }

    .bottom-row {
      .message {
        font-size: 13px;
        color: #666;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        display: block;
      }
    }
  }
}

.delete-button {
  height: 100%;
}
</style>
