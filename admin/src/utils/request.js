import axios from "axios";
import { ElMessage, ElMessageBox } from "element-plus";
import { getToken, clearAuth } from "./auth";
import router from "@/router";

// 创建axios实例
const service = axios.create({
  baseURL: import.meta.env.VITE_APP_BASE_API,
  timeout: 15000,
  headers: {
    "Content-Type": "application/json",
  },
});

let isAuthInvalidHandling = false;

const isLoginRequest = (config) => config?.url?.includes("/auth/login");

const getRequestTokenSnapshot = (config) => {
  if (typeof config?._tokenSnapshot === "string") {
    return config._tokenSnapshot;
  }

  const authHeader = config?.headers?.Authorization || config?.headers?.authorization;
  if (typeof authHeader === "string") {
    return authHeader.replace(/^Bearer\s+/i, "").trim();
  }

  return "";
};

const redirectToLogin = () => {
  const currentRoute = router.currentRoute.value;
  if (currentRoute?.path === "/login") {
    return;
  }

  const redirect = currentRoute?.fullPath || "/";
  router.replace(`/login?redirect=${encodeURIComponent(redirect)}`);
};

const triggerAuthInvalidDialog = (message) => {
  isAuthInvalidHandling = true;
  clearAuth();

  ElMessageBox.confirm(message || "登录已过期，请重新登录", "提示", {
    confirmButtonText: "重新登录",
    cancelButtonText: "取消",
    type: "warning",
    closeOnClickModal: false,
    closeOnPressEscape: false,
  })
    .catch(() => undefined)
    .finally(() => {
      redirectToLogin();
      setTimeout(() => {
        isAuthInvalidHandling = false;
      }, 300);
    });
};

const handleAuthInvalid = (config, message) => {
  if (isLoginRequest(config)) {
    return Promise.reject(new Error(message || "账号或密码错误"));
  }

  const currentToken = getToken() || "";
  const requestToken = getRequestTokenSnapshot(config);

  // 旧请求携带过期 token 返回 401 时，不应清空已更新的新 token
  if (requestToken && currentToken && requestToken !== currentToken) {
    return Promise.reject(new Error(message || "登录状态已更新"));
  }

  if (!currentToken) {
    return Promise.reject(new Error(message || "登录已失效"));
  }

  if (!isAuthInvalidHandling) {
    triggerAuthInvalidDialog(message);
  }

  return Promise.reject(new Error(message || "登录已过期，请重新登录"));
};

// 请求拦截器
service.interceptors.request.use(
  (config) => {
    config.headers = config.headers || {};
    const token = getToken();
    config._tokenSnapshot = token || "";
    
    // 登录接口不需要token，避免使用过期token导致401
    if (!isLoginRequest(config)) {
      if (token) {
        config.headers["Authorization"] = `Bearer ${token}`;
      }
    }
    return config;
  },
  (error) => {
    console.error("请求错误:", error);
    return Promise.reject(error);
  }
);

// 响应拦截器
service.interceptors.response.use(
  (response) => {
    // 如果是 blob 类型响应，直接返回
    if (response.config.responseType === 'blob') {
      return response.data;
    }

    const res = response.data;

    // 根据后端返回格式: { code: 200, message: '', data: {}, timestamp: '' }
    if (res.code !== 200) {
      if (res.code === 401) {
        return handleAuthInvalid(response.config, res.message || "登录已过期，请重新登录");
      }

      if (res.code === 403) {
        ElMessage.error("无权限访问");
        return Promise.reject(new Error(res.message || "无权限访问"));
      }

      ElMessage.error(res.message || "请求失败");
      return Promise.reject(new Error(res.message || "请求失败"));
    }

    return res;
  },
  (error) => {
    console.error("响应错误:", error);

    let message = "网络错误，请稍后重试";
    if (error.response) {
      switch (error.response.status) {
        case 400:
          message = "请求参数错误";
          break;
        case 401:
          return handleAuthInvalid(error.config, "登录已过期，请重新登录");
        case 403:
          message = "拒绝访问";
          break;
        case 404:
          message = "请求地址不存在";
          break;
        case 429:
          message = "请求过于频繁，请稍后再试";
          break;
        case 500:
          message = "服务器内部错误";
          break;
        default:
          message = error.response.data?.message || error.message;
      }
    }

    ElMessage.error(message);
    return Promise.reject(error);
  }
);

export default service;
