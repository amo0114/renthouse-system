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

// 请求拦截器
service.interceptors.request.use(
  (config) => {
    // 登录接口不需要token，避免使用过期token导致401
    const isLoginRequest = config.url?.includes("/auth/login");
    
    if (!isLoginRequest) {
      const token = getToken();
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
      ElMessage.error(res.message || "请求失败");

      // Token过期或未认证
      if (res.code === 401) {
        ElMessageBox.confirm("登录已过期，请重新登录", "提示", {
          confirmButtonText: "重新登录",
          cancelButtonText: "取消",
          type: "warning",
        }).then(() => {
          clearAuth();
          router.push("/login");
        });
      }

      // 无权限
      if (res.code === 403) {
        ElMessage.error("无权限访问");
      }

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
          message = "未授权，请重新登录";
          clearAuth();
          router.push("/login");
          break;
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
