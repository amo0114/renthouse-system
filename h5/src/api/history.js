import request from '@/utils/request'

// 获取浏览历史分页列表
export function getHistoryPage(params, options = {}) {
  return request({
    url: '/browsingHistory/page',
    method: 'get',
    params,
    ...options
  })
}

// 删除单条浏览记录 (预留)
export function deleteHistory(id) {
  return request({
    url: `/browsingHistory/${id}`,
    method: 'delete'
  })
}

// 清空浏览记录 (预留)
export function clearHistory() {
  return request({
    url: '/browsingHistory/clear',
    method: 'delete'
  })
}
