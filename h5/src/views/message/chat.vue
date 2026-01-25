<template>
  <div class="chat-page">
    <van-nav-bar
      :title="targetName"
      left-arrow
      fixed
      placeholder
      @click-left="onClickLeft"
    />

    <div class="chat-container" ref="chatContainer">
      <div v-for="msg in history" :key="msg.id" :class="['msg-item', isSelf(msg) ? 'self' : 'other']">
        <div class="time" v-if="showTime(msg)">{{ msg.time }}</div>
        
        <div class="msg-content">
          <van-image 
            round 
            class="avatar" 
            :src="isSelf(msg) ? myAvatar : targetAvatar" 
          />
          <div class="bubble">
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
import { ref, onMounted, nextTick, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getChatHistory, sendMessage } from '@/api/message'

const route = useRoute()
const router = useRouter()

const targetId = route.query.id
const targetName = route.query.name || '聊天'

const history = ref([])
const inputVal = ref('')
const chatContainer = ref(null)

// 假设当前用户ID
const myId = 123
const myAvatar = 'https://api.dicebear.com/7.x/adventurer/svg?seed=Felix'
const targetAvatar = 'https://api.dicebear.com/7.x/avataaars/svg?seed=Felix' // 简化处理，统一头像

const isSelf = (msg) => msg.senderId === myId

const showTime = (msg) => {
  // 简单处理：总是显示或者根据上一条消息时间间隔判断
  return true
}

const scrollToBottom = () => {
  nextTick(() => {
    if (chatContainer.value) {
      chatContainer.value.scrollTop = chatContainer.value.scrollHeight
    }
  })
}

const loadHistory = async () => {
  const res = await getChatHistory(targetId)
  history.value = res.data
  scrollToBottom()
}

const handleSend = async () => {
  if (!inputVal.value.trim()) return
  
  const content = inputVal.value
  inputVal.value = '' // 清空输入框
  
  // 乐观更新
  const tempMsg = {
    id: Date.now(),
    senderId: myId,
    content: content,
    time: '刚刚',
    type: 'text'
  }
  history.value.push(tempMsg)
  scrollToBottom()
  
  try {
    await sendMessage({ targetId, content })
    // 实际项目中这里可能更新状态
  } catch (error) {
    // 发送失败处理
  }
}

const onClickLeft = () => {
  router.back()
}

onMounted(() => {
  loadHistory()
})
</script>

<style lang="scss" scoped>
$primary: #16a085;
$bg-page: #f5f5f5;

.chat-page {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background-color: $bg-page;
}

.chat-container {
  flex: 1;
  overflow-y: auto;
  padding: 12px 16px;
  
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
      }
    }
    
    &.other {
      .msg-content {
        flex-direction: row;
        
        .bubble {
          background-color: #fff;
          color: #333;
          border-top-left-radius: 2px;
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
  padding-bottom: constant(safe-area-inset-bottom); /* iOS 11.0 */
  padding-bottom: env(safe-area-inset-bottom); /* iOS 11.2 */
}
</style>
