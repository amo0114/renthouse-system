import request from '@/utils/request'

// 模拟数据，实际开发中请对接后端接口
const mockConversations = [
  {
    id: 1,
    targetId: 101,
    targetName: '王管家',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Felix',
    lastMessage: '您好，请问您对这套房子感兴趣吗？',
    lastTime: '10:23',
    unread: 2,
    type: 'landlord'
  },
  {
    id: 2,
    targetId: 102,
    targetName: '李阿姨',
    avatar: 'https://api.dicebear.com/7.x/avataaars/svg?seed=Aneka',
    lastMessage: '这周六方便看房吗？',
    lastTime: '昨天',
    unread: 0,
    type: 'landlord'
  },
  {
    id: 3,
    targetId: 103,
    targetName: '安居客服',
    avatar: 'https://api.dicebear.com/7.x/bottts/svg?seed=Support',
    lastMessage: '您的租房合同已审核通过',
    lastTime: '星期一',
    unread: 1,
    type: 'system'
  }
]

const mockHistory = [
  {
    id: 1,
    senderId: 101, // 对方
    content: '您好，我是这套房子的管家。',
    time: '10:20',
    type: 'text'
  },
  {
    id: 2,
    senderId: 123, // 自己 (假设当前用户ID为123)
    content: '你好，我想问下这套房子采光怎么样？',
    time: '10:21',
    type: 'text'
  },
  {
    id: 3,
    senderId: 101,
    content: '采光非常好的，是朝南的户型，前面没有遮挡。',
    time: '10:22',
    type: 'text'
  },
  {
    id: 4,
    senderId: 101,
    content: '您好，请问您对这套房子感兴趣吗？',
    time: '10:23',
    type: 'text'
  }
]

// 获取消息列表
export function getMessageList() {
  // 模拟异步请求
  return new Promise((resolve) => {
    setTimeout(() => {
      resolve({
        code: 200,
        message: 'success',
        data: mockConversations
      })
    }, 500)
  })
}

// 获取聊天记录
export function getChatHistory(targetId) {
  return new Promise((resolve) => {
    setTimeout(() => {
      resolve({
        code: 200,
        message: 'success',
        data: mockHistory
      })
    }, 500)
  })
}

// 发送消息
export function sendMessage(data) {
  return new Promise((resolve) => {
    setTimeout(() => {
      resolve({
        code: 200,
        message: 'success',
        data: {
          id: Date.now(),
          senderId: 123, // 假设当前用户
          content: data.content,
          time: '刚刚',
          type: 'text'
        }
      })
    }, 300)
  })
}
