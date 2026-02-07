import request from '@/utils/request'

// 1. 创建/获取会话
export function startSession(data) {
  return request({
    url: '/chat/session/start',
    method: 'post',
    data
  })
}

// 2. 获取会话列表
export function getSessionList(params) {
  return request({
    url: '/chat/session/list',
    method: 'get',
    params
  })
}

// 3. 获取消息分页
export function getMessagePage(params) {
  return request({
    url: '/chat/message/page',
    method: 'get',
    params
  })
}

// 4. 发送消息
export function sendMessage(data) {
  return request({
    url: '/chat/message/send',
    method: 'post',
    data
  })
}

// 5. 标记会话已读
export function readSession(data) {
  return request({
    url: '/chat/message/read',
    method: 'post',
    data
  })
}

// 6. 隐藏/删除会话
export function hideSession(data) {
  return request({
    url: '/chat/session/hide',
    method: 'post',
    data
  })
}
