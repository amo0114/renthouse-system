import request from "@/utils/request";

/**
 * 获取操作日志列表（分页）
 * @param {Object} params - 查询参数
 */
export function getLogPage(params) {
  return request({
    url: "/admin/log/page",
    method: "get",
    params,
  });
}

/**
 * 获取日志详情
 * @param {number|string} id - 日志ID
 */
export function getLogDetail(id) {
  return request({
    url: `/admin/log/${id}`,
    method: "get",
  });
}

/**
 * 清空日志
 * @param {Object} data - 清空条件
 * @param {number} data.days - 保留天数
 */
export function clearLog(data) {
  return request({
    url: "/admin/log/clear",
    method: "delete",
    data,
  });
}
