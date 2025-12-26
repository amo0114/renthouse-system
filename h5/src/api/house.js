import request from "@/utils/request";

/**
 * 获取房源列表
 */
export function getHouseList(params) {
  return request({
    url: "/house/list",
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
