import request from '@/utils/request'

/**
 * 提交报修申请
 */
export function submitRepair(data) {
  return request({
    url: '/repair/repairOrder/submit',
    method: 'post',
    data
  })
}

/**
 * 租客获取自己的报修列表
 */
export function getMyRepairPage(params) {
  return request({
    url: '/repair/repairOrder/myPage',
    method: 'get',
    params
  })
}

/**
 * 房东获取报修工单列表
 */
export function getLandlordRepairPage(params) {
  return request({
    url: '/repair/repairOrder/landlordPage',
    method: 'get',
    params
  })
}

/**
 * 房东受理报修
 */
export function handleRepair(id) {
  return request({
    url: `/repair/repairOrder/handle/${id}`,
    method: 'put'
  })
}

/**
 * 房东完成报修并录入费用
 */
export function completeRepair(id, data) {
  return request({
    url: `/repair/repairOrder/complete/${id}`,
    method: 'put',
    data
  })
}

/**
 * 房东拒绝报修
 */
export function rejectRepair(id, data) {
  return request({
    url: `/repair/repairOrder/reject/${id}`,
    method: 'put',
    data
  })
}

/**
 * 租客取消报修
 */
export function cancelRepair(id) {
  return request({
    url: `/repair/repairOrder/cancel/${id}`,
    method: 'put'
  })
}

/**
 * 租客评价工单
 */
export function scoreRepair(id, score) {
  return request({
    url: `/repair/repairOrder/score/${id}`,
    method: 'put',
    params: { score }
  })
}
