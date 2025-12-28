import request from "@/utils/request";

/**
 * 获取统计数据
 */
export function getStatistics() {
  return request({
    url: "/admin/dashboard/statistics",
    method: "get",
  });
}

/**
 * 获取趋势数据
 * @param {Object} params
 * @param {string} params.type - 类型：week/month
 */
export function getTrendData(params) {
  return request({
    url: "/admin/dashboard/trend",
    method: "get",
    params,
  });
}

/**
 * 获取待办事项
 */
export function getTodoList() {
  return request({
    url: "/admin/dashboard/todo",
    method: "get",
  });
}
