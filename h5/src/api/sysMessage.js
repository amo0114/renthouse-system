import request from '@/utils/request'

// 获取消息列表
export function getSysMessageList(params) {
  return request({
    url: '/message/sysMessage/myPage',
    method: 'get',
    params
  })
}

// 标记消息为已读
export function readSysMessage(id) {
  return request({
    url: `/message/sysMessage/markRead/${id}`,
    method: 'post'
  })
}

// 全部已读
export function readAllSysMessage() {
  return request({
    url: '/message/sysMessage/markAllRead',
    method: 'post'
  })
}

// 获取未读计数
export function getUnreadCount() {
  return request({
    url: '/message/sysMessage/unreadCount',
    method: 'get',
    skipAuthRedirect: true,
    skipAuthClear: true,
    skipAuthToast: true
  })
}
