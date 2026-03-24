import request from "@/utils/request";

/**
 * 登录
 */
export function login(data) {
  return request({
    url: "/auth/login",
    method: "post",
    data,
  });
}

/**
 * 注册
 */
export function register(data) {
  return request({
    url: "/auth/register",
    method: "post",
    data,
  });
}

/**
 * 退出登录
 */
export function logout() {
  return request({
    url: "/auth/logout",
    method: "post",
  });
}

/**
 * 获取用户信息
 */
export function getUserInfo() {
  return request({
    url: "/auth/userInfo",
    method: "get",
    skipAuthRedirect: true,
  });
}

/**
 * 刷新Token
 */
export function refreshToken() {
  return request({
    url: "/auth/refresh",
    method: "post",
    skipAuthRedirect: true,
  });
}
