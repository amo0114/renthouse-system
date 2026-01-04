import request from "@/utils/request";

/**
 * 获取房源列表（分页）- 管理端
 * @param {Object} params - 查询参数
 * @param {number} params.page - 页码
 * @param {number} params.size - 每页条数
 * @param {string} [params.keyword] - 关键词
 * @param {number} [params.status] - 状态：0审核中 1已发布 2已租出 3已下架
 */
export function getHousePage(params) {
  return request({
    url: "/house/page",
    method: "get",
    params,
  });
}

/**
 * 获取房源详情
 * @param {number|string} id - 房源ID
 */
export function getHouseDetail(id) {
  return request({
    url: `/house/${id}`,
    method: "get",
  });
}

/**
 * 获取待审核房源列表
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
 * @param {number} id - 房源ID
 * @param {Object} data - 审核信息
 * @param {number} data.status - 审核结果：1通过 3拒绝
 * @param {string} [data.auditRemark] - 审核备注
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
 * @param {number} id - 房源ID
 */
export function offlineHouse(id) {
  return request({
    url: `/admin/house/${id}/offline`,
    method: "put",
  });
}

/**
 * 删除房源
 * @param {number} id - 房源ID
 */
export function deleteHouse(id) {
  return request({
    url: `/house/${id}`,
    method: "delete",
  });
}
