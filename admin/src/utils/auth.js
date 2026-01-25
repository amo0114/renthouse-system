const TOKEN_KEY = "rent_admin_token";
const USER_KEY = "rent_admin_user";

/**
 * 获取Token
 */
export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

/**
 * 设置Token
 */
export function setToken(token) {
  return localStorage.setItem(TOKEN_KEY, token);
}

/**
 * 移除Token
 */
export function removeToken() {
  return localStorage.removeItem(TOKEN_KEY);
}

/**
 * 获取用户信息
 */
export function getUser() {
  const user = localStorage.getItem(USER_KEY);
  return user ? JSON.parse(user) : null;
}

/**
 * 设置用户信息
 */
export function setUser(user) {
  return localStorage.setItem(USER_KEY, JSON.stringify(user));
}

/**
 * 移除用户信息
 */
export function removeUser() {
  return localStorage.removeItem(USER_KEY);
}

/**
 * 清除所有认证信息
 */
export function clearAuth() {
  removeToken();
  removeUser();
}
