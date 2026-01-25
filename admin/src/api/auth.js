import request from "@/utils/request";

/**
 * 管理员登录
 * @param {Object} data - 登录信息
 * @param {string} data.username - 用户名
 * @param {string} data.password - 密码
 */
export function login(data) {
  return request({
    url: "/auth/login",
    method: "post",
    data,
  });
}

/**
 * 获取当前用户信息
 */
export function getUserInfo() {
  return request({
    url: "/auth/userInfo",
    method: "get",
  });
}

/**
 * 登出
 */
export function logout() {
  return request({
    url: "/auth/logout",
    method: "post",
  });
}

/**
 * 刷新Token
 */
export function refreshToken() {
  return request({
    url: "/auth/refresh",
    method: "post",
  });
}
