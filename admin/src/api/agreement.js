import request from "@/utils/request";

/**
 * 获取合同列表（分页）
 * @param {Object} params - 查询参数
 */
export function getAgreementPage(params) {
  return request({
    url: "/admin/agreement/page",
    method: "get",
    params,
  });
}

/**
 * 获取合同详情
 * @param {number|string} id - 合同ID
 */
export function getAgreementDetail(id) {
  return request({
    url: `/admin/agreement/${id}`,
    method: "get",
  });
}

/**
 * 终止合同
 * @param {number} id - 合同ID
 * @param {Object} data - 终止信息
 * @param {string} data.terminateReason - 终止原因
 */
export function terminateAgreement(id, data) {
  return request({
    url: `/admin/agreement/${id}/terminate`,
    method: "put",
    data,
  });
}

/**
 * 导出单条合同
 * @param {number|string} id - 合同ID
 */
export function exportAgreement(id) {
  return request({
    url: `/admin/agreement/${id}/export`,
    method: "get",
    responseType: "blob",
  });
}
