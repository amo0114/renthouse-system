import request from "@/utils/request";

// ==================== 租客端接口 ====================

/**
 * 创建/申请合同
 * @param {Object} data - 合同信息
 */
export function createAgreement(data) {
  return request({
    url: "/agreement/create",
    method: "post",
    data,
  });
}

/**
 * 我的合同列表分页
 * @param {Object} params - 查询参数 { page, limit, status }
 */
export function getMyAgreementPage(params) {
  return request({
    url: "/agreement/myPage",
    method: "get",
    params,
  });
}

/**
 * 合同详情
 * @param {number|string} id - 合同ID
 */
export function getAgreementDetail(id) {
  return request({
    url: `/agreement/detail/${id}`,
    method: "get",
  });
}

/**
 * 租客签署
 * @param {number|string} id - 合同ID
 * @param {string} signUrl - 签名图片URL
 */
export function tenantSign(id, signUrl) {
  return request({
    url: `/agreement/tenantSign/${id}`,
    method: "post",
    data: { signUrl },
  });
}

/**
 * 取消申请
 * @param {number|string} id - 合同ID
 */
export function cancelAgreement(id) {
  return request({
    url: `/agreement/cancel/${id}`,
    method: "post",
  });
}

// ==================== 房东端接口 ====================

/**
 * 收到的合同申请分页
 * @param {Object} params - 查询参数
 */
export function getLandlordAgreementPage(params) {
  return request({
    url: "/agreement/landlordPage",
    method: "get",
    params,
  });
}

/**
 * 同意进入签署
 * @param {number|string} id - 合同ID
 */
export function approveAgreement(id) {
  return request({
    url: `/agreement/approve/${id}`,
    method: "post",
  });
}

/**
 * 拒绝作废
 * @param {number|string} id - 合同ID
 */
export function rejectAgreement(id) {
  return request({
    url: `/agreement/reject/${id}`,
    method: "post",
  });
}

/**
 * 房东签署
 * @param {number|string} id - 合同ID
 * @param {string} signUrl - 签名图片URL
 */
export function landlordSign(id, signUrl) {
  return request({
    url: `/agreement/landlordSign/${id}`,
    method: "post",
    data: { signUrl },
  });
}
