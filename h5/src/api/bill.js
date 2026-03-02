import request from '@/utils/request'

/**
 * 获取租客个人的账单分页列表
 * @param {Object} params - 包含 pageNo, pageSize, status
 */
export function getMyBillPage(params) {
  return request({
    url: '/bill/rentBill/myPage',
    method: 'get',
    params
  })
}

/**
 * 支付账单（模拟支付）
 * @param {number|string} id - 账单ID
 * @param {Object} data - { payType, payAmount }
 */
export function payBill(id, data) {
  return request({
    url: `/bill/rentBill/${id}/pay`,
    method: 'post',
    data
  })
}

/**
 * 获取房东视角的收款记录列表（分页）
 */
export function getLandlordPaymentPage(params) {
  return request({
    url: '/bill/paymentRecord/landlordPage',
    method: 'get',
    params
  })
}

/**
 * 获取房东收入概览
 */
export function getIncomeOverview() {
  return request({
    url: '/bill/income/landlord/overview',
    method: 'get'
  })
}

/**
 * 获取房东收入明细列表
 */
export function getIncomeRecords(params) {
  return request({
    url: '/bill/income/landlord/records',
    method: 'get',
    params
  })
}

/**
 * 获取房东月度收入统计
 */
export function getIncomeMonthlyStats(year) {
  return request({
    url: '/bill/income/landlord/monthly',
    method: 'get',
    params: { year }
  })
}

/**
 * 获取房东收入趋势
 */
export function getIncomeTrend(days) {
  return request({
    url: '/bill/income/landlord/trend',
    method: 'get',
    params: { days }
  })
}
