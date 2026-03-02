import { defineStore } from "pinia";
import { ref, computed } from "vue";
import { login, logout, getUserInfo } from "@/api/auth";
import {
  getToken,
  setToken,
  removeToken,
  setUser,
  getUser,
  clearAuth,
} from "@/utils/auth";
import router from "@/router";

export const useUserStore = defineStore("user", () => {
  // 状态
  const token = ref(getToken() || "");
  const userInfo = ref(getUser() || {});

  // 计算属性
  const isLoggedIn = computed(() => !!token.value);
  const userName = computed(
    () => userInfo.value.nickname || userInfo.value.username || "管理员"
  );
  const avatar = computed(() => userInfo.value.avatar || "");
  const role = computed(() => userInfo.value.role);
  const isAdmin = computed(() => userInfo.value.role === 1);

  // 登录
  async function loginAction(loginForm) {
    try {
      const res = await login(loginForm);
      token.value = res.data.token;
      setToken(res.data.token);

      // 获取用户信息
      await getUserInfoAction();

      return res;
    } catch (error) {
      throw error;
    }
  }

  // 获取用户信息
  async function getUserInfoAction() {
    try {
      const res = await getUserInfo();

      // 检查是否为管理员
      if (res.data.role !== 1) {
        clearAuth();
        throw new Error("无权限访问管理后台");
      }

      userInfo.value = res.data;
      setUser(res.data);
      return res.data;
    } catch (error) {
      throw error;
    }
  }

  // 登出
  async function logoutAction() {
    try {
      await logout();
    } catch (error) {
      console.error("登出失败:", error);
    } finally {
      resetState();
      router.push("/login");
    }
  }

  // 重置状态
  function resetState() {
    token.value = "";
    userInfo.value = {};
    clearAuth();
  }

  return {
    token,
    userInfo,
    isLoggedIn,
    userName,
    avatar,
    role,
    isAdmin,
    loginAction,
    getUserInfoAction,
    logoutAction,
    resetState,
  };
});
