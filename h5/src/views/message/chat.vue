<template>
  <div class="chat-page">
    <van-nav-bar
      :title="peerName"
      left-arrow
      fixed
      placeholder
      @click-left="onClickLeft"
    />

    <div class="chat-container" ref="chatContainer" @scroll="onScroll">
      <!-- 加载更多 loading -->
      <div v-if="loadingMore" class="loading-more">
        <van-loading size="14px">加载历史消息...</van-loading>
      </div>

      <div v-for="msg in processedHistory" :key="msg.id" :class="['msg-item', isSelf(msg) ? 'self' : 'other']">
        <div class="time" v-if="msg.showTimeFlag">{{ formatTime(msg.createTime) }}</div>
        
        <div class="msg-content">
          <van-image 
            round 
            class="avatar" 
            :src="isSelf(msg) ? myAvatar : peerAvatar" 
            @error="handleAvatarError(isSelf(msg))"
          />
          
          <!-- 文本消息 -->
          <div v-if="msg.contentType === 1" class="bubble text">
            {{ msg.content }}
          </div>

          <!-- 图片消息 -->
          <div v-else-if="msg.contentType === 2" class="bubble image">
            <van-image :src="getImageUrl(msg.content)" @click="previewImage(getImageUrl(msg.content))" />
          </div>

          <!-- 房源卡片 -->
          <div v-else-if="msg.contentType === 3" class="bubble card" @click="toHouseDetail(msg.bizId)">
            <div class="house-card">
              <van-image :src="parseCard(msg.content).coverUrl" class="card-img" radius="4" />
              <div class="card-info">
                <div class="card-title van-multi-ellipsis--l2">{{ parseCard(msg.content).title }}</div>
                <div class="card-price">{{ parseCard(msg.content).rent }} 元/月</div>
              </div>
            </div>
          </div>

           <!-- 系统消息 -->
           <div v-else-if="msg.contentType === 4" class="bubble system">
            {{ msg.content }}
          </div>
        </div>
      </div>
    </div>

    <div class="input-area safe-area-bottom">
      <input 
        v-model="inputVal" 
        type="text" 
        class="input-box" 
        placeholder="请输入消息..." 
        @keyup.enter="handleSend"
      />
      <!-- 这里可以加个加号按钮用来发图片，暂时省略 -->
      <van-button 
        type="primary" 
        size="small" 
        :disabled="!inputVal.trim()"
        class="send-btn"
        @click="handleSend"
      >
        发送
      </van-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMessagePage, sendMessage, readSession } from '@/api/chat'
import { useUserStore } from '@/stores/user'
import { useMessageStore } from '@/stores/message'
import { showImagePreview } from 'vant'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const messageStore = useMessageStore()

const sessionId = route.query.sessionId
const peerName = route.query.peerName || '聊天'
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'
const peerAvatar = ref(route.query.peerAvatar || defaultAvatar)
const myAvatar = ref(userStore.userInfo?.avatar || defaultAvatar)

const history = ref([])
const inputVal = ref('')
const chatContainer = ref(null)
const loadingMore = ref(false)
const hasMore = ref(true)
const cursorId = ref(null)

// 预处理消息列表，添加 showTime 字段，避免模板中 O(n²) 计算
const processedHistory = computed(() => {
  return history.value.map((msg, idx) => {
    let showTimeFlag = true
    if (idx > 0) {
      const prev = history.value[idx - 1]
      if (prev?.createTime && msg?.createTime) {
        const prevTime = new Date(prev.createTime).getTime()
        const currTime = new Date(msg.createTime).getTime()
        showTimeFlag = currTime - prevTime > 5 * 60 * 1000
      }
    }
    return { ...msg, showTimeFlag }
  })
})

const isSelf = (msg) => String(msg.fromUserId) === String(userStore.userId)

const formatTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  const now = new Date()

  if (date.toDateString() === now.toDateString()) {
    return date.toTimeString().slice(0, 5)
  }

  if (date.getFullYear() === now.getFullYear()) {
    return `${date.getMonth() + 1}-${date.getDate()} ${date.toTimeString().slice(0, 5)}`
  }

  return `${date.getFullYear()}-${date.getMonth() + 1}-${date.getDate()}`
}

const getImageUrl = (content) => {
  if (!content) return ''
  return content
}

const parseCardCache = new Map()

const parseCard = (content) => {
  if (!content) return {}
  if (typeof content === 'object') return content
  // 使用缓存避免重复解析
  if (parseCardCache.has(content)) {
    return parseCardCache.get(content)
  }
  try {
    const result = JSON.parse(content)
    parseCardCache.set(content, result)
    return result
  } catch (e) {
    return {}
  }
}

const generateUUID = () => {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID()
  }
  return `uuid-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

const previewImage = (url) => {
  if (!url) return
  showImagePreview([url])
}

const toHouseDetail = (houseId) => {
  if (!houseId) return
  router.push(`/house/${houseId}`)
}

const handleAvatarError = (isSelfAvatar) => {
  if (isSelfAvatar) {
    myAvatar.value = defaultAvatar
  } else {
    peerAvatar.value = defaultAvatar
  }
}

const scrollToBottom = (smooth = true) => {
  nextTick(() => {
    if (chatContainer.value) {
      chatContainer.value.scrollTo({
        top: chatContainer.value.scrollHeight,
        behavior: smooth ? 'smooth' : 'auto'
      })
    }
  })
}

const appendMessages = (messages) => {
  if (!messages || messages.length === 0) return

  let newCount = 0
  let added = false

  messages.forEach((msg) => {
    if (String(msg.sessionId) !== String(sessionId)) return
    if (msg.clientMsgId) {
      const tempIndex = history.value.findIndex(h => h.clientMsgId && h.clientMsgId === msg.clientMsgId)
      if (tempIndex >= 0) {
        const replaced = {
          ...history.value[tempIndex],
          ...msg,
          sending: false,
          error: false
        }
        history.value.splice(tempIndex, 1, replaced)
        added = true
        if (String(msg.toUserId) === String(userStore.userId)) {
          newCount += 1
        }
        return
      }
    }

    const exists = history.value.some(h => String(h.id) === String(msg.id))
    if (exists) return
    history.value.push(msg)
    added = true
    if (String(msg.toUserId) === String(userStore.userId)) {
      newCount += 1
    }
  })

  if (added) {
    scrollToBottom()
    markRead()
  }

  if (newCount > 0) {
    messageStore.decrementChat(newCount)
  }
}

const handleWsMessage = (event) => {
  const msg = event?.detail
  if (!msg || !msg.type) return

  if (msg.type === 'CHAT_MESSAGE' && msg.data) {
    appendMessages([msg.data])
  } else if (msg.type === 'CHAT_OFFLINE') {
    appendMessages(msg.data?.messages || [])
  }
}

// 加载历史消息
const loadHistory = async (isLoadMore = false) => {
// ... (原有代码保持不变)
  loadingMore.value = true
  try {
    const res = await getMessagePage({
      sessionId,
      cursorId: cursorId.value,
      size: 20
    })
    
    const { list, nextCursorId, hasMore: more } = res.data
    
    // 如果是初始加载，且 list 为空，直接设为没有更多
    if (!isLoadMore && (!list || list.length === 0)) {
       hasMore.value = false
       loadingMore.value = false
       return
    }

    if (list && list.length > 0) {
      // 后端返回的已经是时间正序 (旧 -> 新)
      const newMessages = list
      
      if (isLoadMore) {
        const oldHeight = chatContainer.value.scrollHeight
        history.value = [...newMessages, ...history.value]
        nextTick(() => {
          const newHeight = chatContainer.value.scrollHeight
          chatContainer.value.scrollTop = newHeight - oldHeight
        })
      } else {
        history.value = newMessages
        scrollToBottom(false)
      }
      
      cursorId.value = nextCursorId
    }
    
    hasMore.value = more
  } catch (error) {
    console.error(error)
  } finally {
    loadingMore.value = false
  }
}

const onScroll = (e) => {
  // 只有当有更多数据，且不是正在加载，且滚动条接近顶部时才触发
  // 增加 contentHeight > clientHeight 的判断，防止不满一屏时无限加载
  if (e.target.scrollTop < 50 && hasMore.value && !loadingMore.value) {
    if (chatContainer.value.scrollHeight > chatContainer.value.clientHeight) {
        loadHistory(true)
    }
  }
}

const handleSend = async () => {
  if (!inputVal.value.trim()) return
  
  const content = inputVal.value
  inputVal.value = '' 
  
  const clientMsgId = generateUUID()

  // 乐观更新：给一个临时大 ID，等发送成功后替换为真实 ID
  const tempId = Date.now() 
  const tempMsg = {
    id: tempId, 
    fromUserId: userStore.userId,
    toUserId: null,
    sessionId: sessionId,
    clientMsgId,
    contentType: 1,
    content: content,
    createTime: new Date().toISOString(),
    sending: true
  }
  history.value.push(tempMsg)
  scrollToBottom()
  
  try {
    const res = await sendMessage({
      sessionId: sessionId,
      clientMsgId: clientMsgId,
      contentType: 1,
      content: content
    })
    const realId = res?.data?.messageId
    const realTime = res?.data?.createTime
    const realToUserId = res?.data?.toUserId
    const idx = history.value.findIndex(h => h.clientMsgId === clientMsgId)
    if (idx >= 0 && realId) {
      const updated = {
        ...history.value[idx],
        id: realId,
        createTime: realTime || history.value[idx].createTime,
        toUserId: realToUserId || history.value[idx].toUserId,
        sending: false,
        error: false
      }
      history.value.splice(idx, 1, updated)
    }
    
  } catch (error) {
    console.error(error)
    tempMsg.error = true
  }
}

const markRead = () => {
  readSession({ sessionId }).catch(console.error)
}

const onClickLeft = () => {
  router.back()
}

onMounted(() => {
  if (sessionId) {
    loadHistory(false)
    markRead()
    const initialUnread = Number(route.query.unreadCount || 0)
    if (initialUnread > 0) {
      messageStore.decrementChat(initialUnread)
    }
  }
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

.chat-page {
  display: flex;
  flex-direction: column;
  // 使用 dvh 解决 iOS Safari 视口高度问题
  height: 100vh;
  height: 100dvh;
  height: calc(var(--vh, 1vh) * 100);
  background-color: $bg-page;
}

.chat-container {
  flex: 1;
  overflow-y: auto;
  padding: 12px 16px;
  
  .loading-more {
    text-align: center;
    padding: 10px;
  }

  .msg-item {
    margin-bottom: 20px;
    
    .time {
      text-align: center;
      font-size: 12px;
      color: #999;
      margin-bottom: 8px;
    }
    
    .msg-content {
      display: flex;
      align-items: flex-start;
      gap: 10px;
      
      .avatar {
        width: 36px;
        height: 36px;
        flex-shrink: 0;
        background: #fff;
      }
      
      .bubble {
        max-width: 70%;
        padding: 10px 14px;
        border-radius: 8px;
        font-size: 14px;
        line-height: 1.5;
        word-break: break-all;
        position: relative;
        
        &.text {
          // 文本样式
        }

        &.image {
          padding: 0;
          background: transparent !important;
          overflow: hidden;
          img {
            max-width: 100%;
            border-radius: 8px;
          }
        }

        &.card {
          padding: 0;
          background: #fff;
          border-radius: 8px;
          overflow: hidden;
          box-shadow: 0 2px 8px rgba(0,0,0,0.05);
          width: 220px;

          .house-card {
            .card-img {
              width: 100%;
              height: 120px;
            }
            .card-info {
              padding: 8px;
              .card-title {
                font-size: 13px;
                color: #333;
                font-weight: 500;
                margin-bottom: 4px;
                line-height: 1.4;
              }
              .card-price {
                color: #ee0a24;
                font-size: 14px;
                font-weight: 600;
              }
            }
          }
        }

        &.system {
           background-color: transparent !important;
           color: #999 !important;
           font-size: 12px;
           text-align: center;
           width: 100%;
           max-width: 100%;
           padding: 0;
        }
      }
    }
    
    &.other {
      .msg-content {
        flex-direction: row;
        
        .bubble {
          background-color: #fff;
          color: #333;
          border-top-left-radius: 2px;
          
          &:not(.image):not(.card):not(.system) {
             box-shadow: 0 1px 2px rgba(0,0,0,0.05);
          }
        }
      }
    }
    
    &.self {
      .msg-content {
        flex-direction: row-reverse;
        
        .bubble {
          background-color: $primary;
          color: #fff;
          border-top-right-radius: 2px;

          &.card {
            background-color: #fff; // 卡片始终白底
            color: #333;
          }
        }
      }
    }
  }
}

.input-area {
  background-color: #fff;
  padding: 10px 12px;
  display: flex;
  align-items: center;
  gap: 10px;
  border-top: 1px solid #eee;
  
  .input-box {
    flex: 1;
    height: 36px;
    background-color: #f7f8fa;
    border: none;
    border-radius: 18px;
    padding: 0 16px;
    font-size: 14px;
    
    &:focus {
      outline: none;
      background-color: #fff;
      box-shadow: 0 0 0 1px $primary inset;
    }
  }
  
  .send-btn {
    width: 60px;
    border-radius: 18px;
    background-color: $primary;
    border-color: $primary;
  }
}

.safe-area-bottom {
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}
</style>
