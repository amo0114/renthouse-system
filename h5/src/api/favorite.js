import request from "@/utils/request";

/**
 * 获取收藏列表
 * @param {object} params 分页参数
 */
export function getFavoriteList(params) {
  return request({
    url: "/favorites/page",
    method: "get",
    params,
  });
}

/**
 * 查询是否已收藏
 * @param {string|number} houseId 房源ID
 */
export function getFavoriteStatus(houseId) {
  return request({
    url: `/favorites/status/${houseId}`,
    method: "get",
  });
}

/**
 * 添加收藏
 * @param {string|number} houseId 房源ID
 */
export function addFavorite(houseId) {
  return request({
    url: `/favorites/${houseId}`,
    method: "post",
  });
}

/**
 * 取消收藏
 * @param {string|number} houseId 房源ID
 */
export function removeFavorite(houseId) {
  return request({
    url: `/favorites/${houseId}`,
    method: "delete",
  });
}
