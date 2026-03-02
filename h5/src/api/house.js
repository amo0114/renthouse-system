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
 * 获取字典列表
 */
export function getDictList(code) {
  return request({
    url: `/dict/list/${code}`,
    method: "get",
  });
}
