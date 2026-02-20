import { defineStore } from "pinia";
import { ref, computed } from "vue";
import {
  getToken,
  setToken,
  removeToken,
  getUser,
  setUser,
  clearAuth,
} from "@/utils/auth";

import { getUserInfo as fetchUserInfo, refreshToken as refreshUserToken, logout as logoutApi } from "@/api/auth";

export const useUserStore = defineStore("user", () => {
  // 状态
  const token = ref(getToken() || "");
  const userInfo = ref(getUser() || {});
  // 角色视角：房东切换查看租客/房东身份的视图
  const roleView = ref('landlord'); // 'landlord' 或 'tenant'

  // 计算属性
  const isLogin = computed(() => !!token.value);
  const userId = computed(() => userInfo.value?.id);
  const userName = computed(
    () => userInfo.value?.nickname || userInfo.value?.username
  );
  // 角色: 1-管理员 2-房东 3-租客
  const userRole = computed(() => userInfo.value?.role);
  const isLandlord = computed(() => Number(userInfo.value?.role) === 2);
  const isTenant = computed(() => Number(userInfo.value?.role) === 3);

  // 设置角色视角
  function setRoleView(view) {
    roleView.value = view;
  }

  // 方法
  function setLoginInfo(tokenValue, user) {
    token.value = tokenValue;
    userInfo.value = user || {};
    setToken(tokenValue);
    setUser(userInfo.value);
  }

  async function logout() {
    try {
      console.log('正在请求后端退出接口...');
      await logoutApi();
      console.log('后端退出接口调用成功');
    } catch (error) {
      console.error("后端退出接口调用失败 (这通常是因为 Token 已过期被拦截，属正常现象):", error);
    } finally {
      token.value = "";
      userInfo.value = {};
      clearAuth();
    }
  }

  function updateUserInfo(user) {
    userInfo.value = { ...userInfo.value, ...user };
    setUser(userInfo.value);
  }

  async function getUserInfo() {
    try {
      const res = await fetchUserInfo();
      updateUserInfo(res.data);
      return res.data;
    } catch (error) {
      console.error("Failed to get user info:", error);
      throw error;
    }
  }

  async function refreshToken() {
    try {
      const res = await refreshUserToken();
      const { token: newToken, userInfo: newUserInfo } = res.data;
      setLoginInfo(newToken, newUserInfo);
      return res.data;
    } catch (error) {
      console.error("Failed to refresh token:", error);
      // 刷新失败，强制退出
      logout();
      throw error;
    }
  }

  return {
    token,
    userInfo,
    roleView,
    isLogin,
    userId,
    userName,
    userRole,
    isLandlord,
    isTenant,
    setLoginInfo,
    logout,
    updateUserInfo,
    getUserInfo,
    refreshToken,
    setRoleView,
  };
});
