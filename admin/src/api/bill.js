import request from "@/utils/request";

/**
 * 获取账单列表（分页）
 * @param {Object} params - 查询参数
 */
export function getBillPage(params) {
  return request({
    url: "/admin/bill/page",
    method: "get",
    params,
  });
}

/**
 * 获取账单详情
 * @param {number|string} id - 账单ID
 */
export function getBillDetail(id) {
  return request({
    url: `/admin/bill/${id}`,
    method: "get",
  });
}

/**
 * 确认账单已支付（核销）
 * @param {number} id - 账单ID
 */
export function confirmBillPaid(id) {
  return request({
    url: `/admin/bill/${id}/confirm`,
    method: "put",
  });
}

/**
 * 作废账单
 * @param {number} id - 账单ID
 */
export function voidBill(id) {
  return request({
    url: `/admin/bill/${id}/void`,
    method: "put",
  });
}
