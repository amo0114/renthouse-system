import request from "@/utils/request";

/**
 * 获取房源列表
 */
export function getHouseList(params) {
  return request({
    url: "/house/page",
    method: "get",
    params,
  });
}

/**
 * 获取房源详情
 */
export function getHouseDetail(id) {
  return request({
    url: `/house/${id}`,
    method: "get",
  });
}

/**
 * 获取首页统计数据
 */
export function getHomeStats() {
  return request({
    url: "/house/home-stats",
    method: "get",
  });
}

/**
 * 获取附近房源
 * @param {Object} params - 查询参数
 * @param {string} params.cityAdcode - 城市代码
 * @param {string} params.districtAdcode - 区县代码
 * @param {number} params.longitude - 用户经度
 * @param {number} params.latitude - 用户纬度
 * @param {number} params.radius - 搜索半径(公里)，默认5
 * @param {number} params.limit - 返回数量，默认10
 */
export function getNearbyHouses(params) {
  return request({
    url: "/house/nearby",
    method: "get",
    params,
  });
}

/**
 * 获取字典列表
 */
export function getDictList(code) {
  return request({
    url: `/dict/list/${code}`,
    method: "get",
  });
}
