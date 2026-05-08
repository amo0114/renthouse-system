import request from "@/utils/request";

/**
 * 房源分页列表
 * @param {Object} params - 查询参数
 * @param {number} params.pageNo - 页码
 * @param {number} params.pageSize - 每页条数
 * @param {string} [params.keyword] - 关键词(标题/地址)
 * @param {number} [params.status] - 状态：0审核中 1已发布 2已租出 3已下架
 */
export function getHousePage(params) {
  return request({
    url: "/admin/house/page",
    method: "get",
    params,
  });
}

/**
 * 房源详情
 * @param {number|string} id - 房源ID
 */
export function getHouseDetail(id) {
  return request({
    url: `/house/${id}`,
    method: "get",
  });
}

/**
 * 删除房源
 * @param {number|string} id - 房源ID
 */
export function deleteHouse(id) {
  return request({
    url: `/admin/house/${id}`,
    method: "delete",
  });
}

/**
 * 待审核列表
 * @param {Object} params - 查询参数
 */
export function getPendingHouseList(params) {
  return request({
    url: "/admin/house/pending",
    method: "get",
    params,
  });
}

/**
 * 审核房源
 * @param {number|string} id - 房源ID
 * @param {Object} data - 审核信息
 * @param {number} data.status - 审核结果：1通过 3拒绝
 * @param {string} [data.auditRemark] - 审核备注(拒绝时必填)
 */
export function auditHouse(id, data) {
  return request({
    url: `/admin/house/${id}/audit`,
    method: "put",
    data,
  });
}

/**
 * 下架房源
 * @param {number|string} id - 房源ID
 * @param {Object} data - 下架信息
 * @param {string} data.offlineReason - 下架原因
 */
export function offlineHouse(id, data) {
  return request({
    url: `/admin/house/${id}/offline`,
    method: "put",
    data,
  });
}
