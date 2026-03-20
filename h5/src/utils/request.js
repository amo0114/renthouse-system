import axios from "axios";
import { showToast } from "vant";
import { getToken, clearAuth } from "./auth";
import router from "@/router";
import { useUserStore } from "@/stores/user";
import { useMessageStore } from "@/stores/message";
import JSONBig from 'json-bigint';

// 创建 axios 实例
const service = axios.create({
  baseURL: import.meta.env.VITE_APP_BASE_API,
  timeout: 15000,
  transformResponse: [
    function (data) {
      try {
        if (data === '' || data === null || data === undefined) {
          return {};
        }
        // 如果 data 已经是对象（可能被其他拦截器处理过），直接返回
        if (typeof data === 'object') {
          return data;
        }
        // 如果是字符串，尝试解析
        // json-bigint 可能导出为 default, 也可能是 named export, 取决于环境
        // 这里尝试直接调用，如果报错说明需要 .default
        let parser = JSONBig;
        if (typeof parser !== 'function' && parser.default) {
            parser = parser.default;
        }
        return parser({ storeAsString: true }).parse(data)
      } catch (err) {
        console.warn('JSONBig parsing failed, falling back to raw/default:', err);
        try {
            return JSON.parse(data);
        } catch (e) {
            return data;
        }
      }
    }
  ]
});

let isAuthInvalidHandling = false;

const handleAuthInvalid = (config, message) => {
  if (config?.url && config.url.includes("/login")) {
    return Promise.reject(new Error(message || "账号或密码错误"));
  }

  if (!isAuthInvalidHandling) {
    isAuthInvalidHandling = true;
    const userStore = useUserStore();
    const messageStore = useMessageStore();
    userStore.token = "";
    userStore.userInfo = {};
    messageStore.clear(); // 清理未读消息状态，避免重新登录后显示旧数据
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

    // 兼容处理：如果后端直接返回了数据对象（没有code字段），或者 code 为 undefined，默认视为成功
    // 同时也兼容 code === 0 的情况（有些系统习惯用 0 表示成功）
    if (res.code === undefined || res.code === 200 || res.code === 0) {
      // 如果没有 code 字段，手动包装一下，防止后面 res.data 拿不到
      if (res.code === undefined) {
        return { code: 200, data: res, msg: 'success' };
      }
      return res;
    }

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
