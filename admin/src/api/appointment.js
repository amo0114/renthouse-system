import request from "@/utils/request";

/**
 * 获取预约列表（分页）
 * @param {Object} params - 查询参数
 */
export function getAppointmentPage(params) {
  return request({
    url: "/admin/appointment/page",
    method: "get",
    params,
  });
}

/**
 * 获取预约详情
 * @param {number|string} id - 预约ID
 */
export function getAppointmentDetail(id) {
  return request({
    url: `/admin/appointment/${id}`,
    method: "get",
  });
}
