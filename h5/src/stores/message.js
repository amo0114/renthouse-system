import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getUnreadCount } from '@/api/sysMessage'
import { getToken } from '@/utils/auth'

export const useMessageStore = defineStore('message', () => {
  const sysUnread = ref(0)
  const chatUnread = ref(0)
  
  const totalUnread = computed(() => {
    return sysUnread.value + chatUnread.value
  })

  // 获取未读总数
  const fetchUnreadCount = async () => {
    const token = getToken()
    if (!token) return
    
    try {
      const res = await getUnreadCount()
      if (res.code === 200) {
        sysUnread.value = res.data.sysUnreadCount || 0
        chatUnread.value = res.data.chatUnreadCount || 0
      }
    } catch (error) {
      console.error('Fetch unread count failed', error)
    }
  }

  // 增量更新（WebSocket收到消息时调用）
  const incrementSys = () => sysUnread.value++
  const incrementChat = () => chatUnread.value++
  const incrementSysBy = (count = 1) => {
    sysUnread.value += Math.max(0, count)
  }
  const incrementChatBy = (count = 1) => {
    chatUnread.value += Math.max(0, count)
  }
  
  // 减少（阅读后调用）
  const decrementSys = (count = 1) => {
    sysUnread.value = Math.max(0, sysUnread.value - count)
  }
  const decrementChat = (count = 1) => {
    chatUnread.value = Math.max(0, chatUnread.value - count)
  }

  // 清空（退出登录时）
  const clear = () => {
    sysUnread.value = 0
    chatUnread.value = 0
  }

  return {
    sysUnread,
    chatUnread,
    totalUnread,
    fetchUnreadCount,
    incrementSys,
    incrementChat,
    incrementSysBy,
    incrementChatBy,
    decrementSys,
    decrementChat,
    clear
  }
})
