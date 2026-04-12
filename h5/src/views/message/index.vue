<template>
  <div class="message-page">
    <!-- 顶部导航 -->
    <van-nav-bar title="消息" fixed placeholder :border="false">
      <template #right v-if="isLandlord">
        <div class="role-switch" @click="showRoleSheet = true">
          <span class="role-tag" :class="roleView">
            {{ roleView === 'landlord' ? '房东' : '租客' }}
          </span>
          <van-icon name="arrow-down" size="12" />
        </div>
      </template>
    </van-nav-bar>

    <!-- 角色切换弹窗 -->
    <van-action-sheet
      v-model:show="showRoleSheet"
      :actions="roleActions"
      cancel-text="取消"
      close-on-click-action
      @select="onRoleSelect"
    />

    <!-- 消息列表 -->
    <div class="message-list">
      <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
        <van-list
          v-model:loading="loading"
          :finished="finished"
          finished-text="没有更多了"
          @load="onLoad"
        >
          <van-swipe-cell v-for="item in list" :key="item.sessionId">
            <div class="chat-item" @click="toChat(item)">
              <div class="avatar-box">
                <van-image round :src="item.peerAvatar || defaultAvatar" class="avatar" />
                <span v-if="item.unreadCount > 0" class="badge">{{ item.unreadCount }}</span>
              </div>

              <div class="content-box">
                <div class="top-row">
                  <span class="name">{{ getPeerName(item) }}</span>
                  <span class="time">{{ formatTime(item.lastMsgTime) }}</span>
                </div>
                <div class="bottom-row">
                  <span class="message">{{ getMsgPreview(item) }}</span>
                </div>
              </div>
            </div>
            <template #right>
              <van-button square text="删除" type="danger" class="delete-button" @click.stop="handleDelete(item)" />
            </template>
          </van-swipe-cell>
        </van-list>

        <!-- 空状态 -->
        <van-empty
          v-if="finished && list.length === 0"
          :description="emptyDescription"
        >
          <div class="empty-actions" v-if="isLandlord">
            <button type="button" class="ios-btn-secondary" @click="switchRoleView">
              切换到{{ alternateRoleLabel }}
            </button>
          </div>
        </van-empty>
      </van-pull-refresh>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { getSessionList, hideSession } from '@/api/chat'
import { showToast, showDialog } from 'vant'
import { useMessageStore } from '@/stores/message'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const messageStore = useMessageStore()
const userStore = useUserStore()
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'
const cursorLastMsgId = ref(null)
const cursorSessionId = ref(null)
const isLandlord = computed(() => userStore.isLandlord)
// 使用 store 中的 roleView，保持状态
const roleView = computed(() => userStore.roleView)
const showRoleSheet = ref(false)
const alternateRoleLabel = computed(() => (roleView.value === 'landlord' ? '租客视角' : '房东视角'))
const emptyDescription = computed(() => {
  if (!isLandlord.value) {
    return '暂时还没有聊天记录，去联系房东后会显示在这里'
  }

  return roleView.value === 'landlord'
    ? '当前房东视角暂无消息，可切换到租客视角查看'
    : '当前租客视角暂无消息，可切换到房东视角查看'
})

const roleActions = [
  { name: '我是房东', value: 'landlord', subname: '查看与租客的聊天' },
  { name: '我是租客', value: 'tenant', subname: '查看与房东的聊天' }
]

const onRoleSelect = (action) => {
  if (action.value !== roleView.value) {
    userStore.setRoleView(action.value)
    onRoleChange()
  }
}

const updateSessionList = (msg) => {
  if (!msg?.sessionId) return
  const idx = list.value.findIndex(i => String(i.sessionId) === String(msg.sessionId))
  if (idx < 0) return

  const item = { ...list.value[idx] }
  item.lastMsgId = msg.id
  item.lastMsgType = msg.contentType
  item.lastMsgContent = msg.content
  item.lastMsgTime = msg.createTime
  item.unreadCount = (item.unreadCount || 0) + 1

  list.value.splice(idx, 1)
  list.value.unshift(item)
}

const handleWsMessage = (e) => {
  const msg = e?.detail
  if (!msg || !msg.type) return

  if (msg.type === 'CHAT_MESSAGE' && msg.data) {
    updateSessionList(msg.data)
  } else if (msg.type === 'CHAT_OFFLINE') {
    const messages = msg.data?.messages || []
    if (Array.isArray(messages)) {
      messages.forEach(updateSessionList)
    }
  }
}

const onLoad = async () => {
  try {
    // 强制校正视角，防止默认值导致拉取错误列表
    userStore.ensureRoleView()

    if (refreshing.value) {
      list.value = []
      cursorLastMsgId.value = null
      cursorSessionId.value = null
      refreshing.value = false
    }

    const res = await getSessionList({
      size: 20,
      cursorLastMsgId: cursorLastMsgId.value,
      cursorSessionId: cursorSessionId.value,
      roleType: roleView.value
    })
    
    // 安全解构，防止 res.data 为 null
    const data = res.data || {}
    const { list: newData, nextCursorLastMsgId, nextCursorSessionId, hasMore } = data
    
    if (newData && newData.length > 0) {
      list.value.push(...newData)
      cursorLastMsgId.value = nextCursorLastMsgId
      cursorSessionId.value = nextCursorSessionId
    }

    loading.value = false
    // 只有当明确返回 false 或者没有新数据时才认为结束
    if (hasMore === false || !newData || newData.length === 0) {
      finished.value = true
    }
    
    // 顺便刷新一下总未读数
    messageStore.fetchUnreadCount()
  } catch (error) {
    loading.value = false
    finished.value = true
    console.error('加载消息列表失败:', error)
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  onLoad()
}

const onRoleChange = () => {
  list.value = []
  cursorLastMsgId.value = null
  cursorSessionId.value = null
  finished.value = false
  loading.value = true
  onLoad()
}

const switchRoleView = () => {
  if (!isLandlord.value) return

  userStore.setRoleView(roleView.value === 'landlord' ? 'tenant' : 'landlord')
  onRoleChange()
}

const toChat = (item) => {
  router.push({
    path: '/message/chat',
    query: {
      sessionId: item.sessionId,
      peerName: getPeerName(item),
      peerAvatar: item.peerAvatar,
      unreadCount: item.unreadCount
    }
  })
}

const handleDelete = (item) => {
  showDialog({
    title: '提示',
    message: '确认删除该会话吗？',
    showCancelButton: true,
  }).then(async () => {
    try {
      await hideSession({ sessionId: item.sessionId })
      list.value = list.value.filter(i => i.sessionId !== item.sessionId)
      showToast('删除成功')
    } catch (error) {
      console.error(error)
    }
  })
}

const getPeerName = (item) => {
  const baseName = item?.peerName || '用户'
  if (!isLandlord.value) return baseName
  const suffix = roleView.value === 'landlord' ? '租客' : '房东'
  return `${baseName}（${suffix}）`
}

const formatTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  const now = new Date()
  
  if (date.toDateString() === now.toDateString()) {
    // 今天显示 时:分
    return date.toTimeString().substr(0, 5)
  } else {
    // 以前显示 月-日
    return `${date.getMonth() + 1}-${date.getDate()}`
  }
}

const getMsgPreview = (item) => {
  // 1-文字 2-图片 3-房源卡片 4-系统消息
  switch(item.lastMsgType) {
    case 2: return '[图片]'
    case 3: return '[房源]'
    case 4: return '[系统消息]'
    default: return item.lastMsgContent || ''
  }
}

onMounted(() => {
  userStore.ensureRoleView()
  window.addEventListener('ws-message', handleWsMessage)
})

onUnmounted(() => {
  window.removeEventListener('ws-message', handleWsMessage)
})
</script>

<style lang="scss" scoped>
// 使用全局变量
$primary: $primary-color;
$bg-page: $background-color;
$border-color: $border-color;

.message-page {
  min-height: 100vh;
  background: $bg-page;
  padding-bottom: env(safe-area-inset-bottom);
}

:deep(.van-nav-bar) {
  background-color: #fff;
  .van-nav-bar__title {
    font-weight: 600;
  }
}

// 角色切换按钮
.role-switch {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border-radius: 12px;
  background: #f5f5f5;
  cursor: pointer;

  .role-tag {
    font-size: 12px;
    font-weight: 500;
    padding: 2px 6px;
    border-radius: 8px;
    background: #e8e8e8;
    color: #666;

    &.landlord {
      background: rgba(22, 160, 133, 0.15);
      color: #16a085;
    }

    &.tenant {
      background: rgba(255, 153, 0, 0.15);
      color: #ff9900;
    }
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

.empty-actions {
  display: flex;
  justify-content: center;
  margin-top: 16px;

  .ios-btn-secondary {
    padding: 8px 16px;
    background: transparent;
    border: 1px solid $border-color;
    color: #666;
    border-radius: 16px;
    font-size: 13px;

    &:active {
      background: #f5f5f5;
    }
  }
}
</style>
