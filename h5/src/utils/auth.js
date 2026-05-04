import { showToast } from "vant";
import router from "@/router";
import { useUserStore } from "@/stores/user";
import { useMessageStore } from "@/stores/message";

const TOKEN_KEY = "rent_house_token";
const USER_KEY = "rent_house_user";

// Token 操作
export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  return localStorage.setItem(TOKEN_KEY, token);
}

export function removeToken() {
  return localStorage.removeItem(TOKEN_KEY);
}

// 用户信息操作
export function getUser() {
  const user = localStorage.getItem(USER_KEY);
  if (!user || user === "undefined") {
    return null;
  }
  try {
    return JSON.parse(user);
  } catch (e) {
    console.error("Error parsing user info:", e);
    removeUser();
    return null;
  }
}

export function setUser(user) {
  return localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function removeUser() {
  return localStorage.removeItem(USER_KEY);
}

// 清除所有登录信息
export function clearAuth() {
  removeToken();
  removeUser();
}

let isAuthInvalidHandling = false;

/**
 * 公共 401 处理：清理用户状态 + Toast 提示 + 跳转登录页
 *
 * 同时被 axios 拦截器（utils/request.js）与 SSE store（modules/ai）调用，
 * 避免重复实现。SSE 场景无需 token snapshot 比较（fetch 没有重试场景）。
 *
 * @param {string} [message] - 提示消息
 */
export function notifyAuthInvalid(message) {
  if (isAuthInvalidHandling) return;
  isAuthInvalidHandling = true;

  try {
    const userStore = useUserStore();
    const messageStore = useMessageStore();
    userStore.token = "";
    userStore.userInfo = {};
    messageStore.clear();
    clearAuth();

    showToast(message || "登录已过期，请重新登录");

    const currentPath = router.currentRoute.value.fullPath || "/";
    router.replace(`/login?redirect=${encodeURIComponent(currentPath)}`);
  } finally {
    setTimeout(() => { isAuthInvalidHandling = false; }, 500);
  }
}
