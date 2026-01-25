import request from "@/utils/request";

/**
 * 房东发布房源
 * @param {object} data 房源表单数据
 */
export function publishHouse(data) {
  return request({
    url: "/house/landlord/publish",
    method: "post",
    data,
  });
}

/**
 * 房东更新房源
 * @param {string|number} id 房源ID
 * @param {object} data 房源表单数据
 */
export function updateHouse(id, data) {
  return request({
    url: `/house/landlord/${id}`,
    method: "put",
    data,
  });
}

/**
 * 获取房东房源详情 (用于编辑回显)
 * @param {string|number} id 房源ID
 */
export function getLandlordHouseDetail(id) {
  return request({
    url: `/house/landlord/${id}`,
    method: "get",
  });
}

/**
 * 获取房东房源列表
 */
export function getLandlordHouseList(params) {
  return request({
    url: "/house/landlord/page",
    method: "get",
    params,
  });
}

/**
 * 房源上下架
 */
export function toggleHouseStatus(id) {
  return request({
    url: `/house/landlord/${id}/status`,
    method: "put",
  });
}

/**
 * 删除房源
 */
export function deleteHouse(id) {
  return request({
    url: `/house/landlord/${id}`,
    method: "delete",
  });
}
