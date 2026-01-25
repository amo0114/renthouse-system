import axios from "axios";
import { showToast } from "vant";
import { getToken, clearAuth } from "./auth";
import router from "@/router";
import { useUserStore } from "@/stores/user";

// 创建 axios 实例
const service = axios.create({
  baseURL: import.meta.env.VITE_APP_BASE_API,
  timeout: 15000,
});

let isAuthInvalidHandling = false;

const handleAuthInvalid = (config, message) => {
  if (config?.url && config.url.includes("/login")) {
    return Promise.reject(new Error(message || "账号或密码错误"));
  }

  if (!isAuthInvalidHandling) {
    isAuthInvalidHandling = true;
    const userStore = useUserStore();
    userStore.token = "";
    userStore.userInfo = {};
    clearAuth();
    showToast(message || "登录已过期，请重新登录");
    const redirect = router.currentRoute.value.fullPath || "/";
    router.replace(`/login?redirect=${encodeURIComponent(redirect)}`);
    setTimeout(() => {
      isAuthInvalidHandling = false;
    }, 500);
  }

  return Promise.reject(new Error(message || "登录已过期"));
};

// 请求拦截器
service.interceptors.request.use(
  (config) => {
    // 添加 Token (Bearer格式)
    const token = getToken();
    if (token) {
      config.headers["Authorization"] = `Bearer ${token}`;
    }
    console.log('Request:', config.url, config);
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

// 响应拦截器
service.interceptors.response.use(
  (response) => {
    const res = response.data;

    // 业务状态码判断
    if (res.code !== 200) {
      const isAuthInvalid =
        res.code === 401 ||
        res.code === 403 ||
        res.code === "TOKEN_INVALID";
      if (isAuthInvalid) {
        return handleAuthInvalid(response.config, res.message);
      }

      showToast(res.message || "请求失败");
      return Promise.reject(new Error(res.message || "请求失败"));
    }

    return res;
  },
  (error) => {
    console.error("请求错误:", error);
    
    // 处理 HTTP 状态码 401/403 的情况
    if (error.response && (error.response.status === 401 || error.response.status === 403)) {
      return handleAuthInvalid(error.config, "登录已过期，请重新登录");
    }

    let message = "网络异常，请稍后重试";
    if (error.response) {
      switch (error.response.status) {
        case 403:
          message = "没有权限访问";
          break;
        case 404:
          message = "请求资源不存在";
          break;
        case 500:
          message = "服务器错误";
          break;
      }
    }

    showToast(message);
    return Promise.reject(error);
  }
);

export default service;
