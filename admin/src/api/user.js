import request from "@/utils/request";

/**
 * 获取用户列表（分页）
 * @param {Object} params - 查询参数
 * @param {number} params.pageNo - 页码
 * @param {number} params.pageSize - 每页条数
 * @param {string} [params.keyword] - 关键词（用户名/手机号）
 * @param {number} [params.role] - 角色：1管理员 2房东 3租客
 * @param {number} [params.status] - 状态：0禁用 1正常
 * @param {string} [params.orderBy] - 排序字段（如：createTime, id）
 * @param {string} [params.order] - 排序方式：asc升序 desc降序
 */
export function getUserPage(params) {
  return request({
    url: "/admin/user/page",
    method: "get",
    params,
  });
}

/**
 * 获取用户详情
 * @param {number|string} id - 用户ID
 */
export function getUserDetail(id) {
  return request({
    url: `/admin/user/${id}`,
    method: "get",
  });
}

/**
 * 修改用户状态
 * @param {number} id - 用户ID
 * @param {number} status - 状态：0禁用 1正常
 */
export function updateUserStatus(id, status) {
  return request({
    url: `/admin/user/${id}/status`,
    method: "put",
    params: { status },
  });
}

/**
 * 更新用户信息
 * @param {Object} data - 用户信息
 */
export function updateUser(data) {
  return request({
    url: "/admin/user",
    method: "put",
    data,
  });
}

/**
 * 删除用户
 * @param {number} id - 用户ID
 */
export function deleteUser(id) {
  return request({
    url: `/admin/user/${id}`,
    method: "delete",
  });
}
