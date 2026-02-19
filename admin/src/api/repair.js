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
