import request from '@/utils/request'

// 获取个人资料
export function getUserProfile() {
  return request({
    url: '/user/profile',
    method: 'get'
  })
}

// 更新个人资料
export function updateUserProfile(data) {
  return request({
    url: '/user/profile',
    method: 'put',
    data
  })
}

// 修改密码
export function updateUserPassword(data) {
  return request({
    url: '/user/password',
    method: 'post',
    data
  })
}
