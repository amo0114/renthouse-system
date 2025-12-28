import request from "@/utils/request";

/**
 * 获取报修列表（分页）
 * @param {Object} params - 查询参数
 */
export function getRepairPage(params) {
  return request({
    url: "/admin/repair/page",
    method: "get",
    params,
  });
}

/**
 * 获取报修详情
 * @param {number|string} id - 报修ID
 */
export function getRepairDetail(id) {
  return request({
    url: `/admin/repair/${id}`,
    method: "get",
  });
}

/**
 * 处理报修（开始处理）
 * @param {number} id - 报修ID
 * @param {Object} data - 处理信息
 */
export function handleRepair(id, data) {
  return request({
    url: `/admin/repair/${id}/handle`,
    method: "put",
    data,
  });
}

/**
 * 完成报修
 * @param {number} id - 报修ID
 * @param {Object} data - 完成信息
 */
export function completeRepair(id, data) {
  return request({
    url: `/admin/repair/${id}/complete`,
    method: "put",
    data,
  });
}
