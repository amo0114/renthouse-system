import axios from "axios";
import { showToast } from "vant";
import { getToken, clearAuth, notifyAuthInvalid } from "./auth";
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

const isProtectedRoute = () => {
  const currentRoute = router.currentRoute.value;
  return currentRoute?.matched?.some((record) => record.meta?.requireAuth) === true;
};

const inlineAuthCleanup = () => {
  const userStore = useUserStore();
  const messageStore = useMessageStore();
  userStore.token = "";
  userStore.userInfo = {};
  messageStore.clear();
  clearAuth();
};

let isAuthInvalidHandling = false;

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

const shouldRedirectOnAuthInvalid = (config) => {
  if (config?.skipAuthRedirect === true) {
    return false;
  }

  if (config?.requireAuth === true) {
    return true;
  }

  return isProtectedRoute();
};

const handleAuthInvalid = (config, message) => {
  if (config?.url && config.url.includes("/login")) {
    return Promise.reject(new Error(message || "账号或密码错误"));
  }

  const currentToken = getToken() || "";
  const requestToken = getRequestTokenSnapshot(config);

  // 旧请求带着过期 token 返回 401 时，不应把当前已更新的新 token 一并清掉
  if (requestToken && currentToken && requestToken !== currentToken) {
    return Promise.reject(new Error(message || "登录状态已更新"));
  }

  const hadToken = !!currentToken;
  if (!hadToken) {
    return Promise.reject(new Error(message || "登录已失效"));
  }

  if (config?.skipAuthClear === true) {
    if (config?.skipAuthToast !== true) {
      showToast(message || "登录已失效");
    }
    return Promise.reject(new Error(message || "登录已失效"));
  }

  if (isAuthInvalidHandling) {
    return Promise.reject(new Error(message || "登录已过期"));
  }
  isAuthInvalidHandling = true;

  try {
    if (config?.skipAuthToast !== true) {
      if (shouldRedirectOnAuthInvalid(config)) {
        notifyAuthInvalid(message);
      } else {
        // 受 skipAuthRedirect / 非保护路由约束：toast + 清 store，但不跳登录页
        // 保留 Phase 3a 之前的 axios 行为（getUserInfo / refreshToken 等）
        showToast(message || "登录已过期，请重新登录");
        inlineAuthCleanup();
      }
    } else {
      // skipAuthToast 场景：仍清理 store，但不触发 toast 与跳转
      inlineAuthCleanup();
    }
  } finally {
    // 500ms 重入窗口：抑制并发 401 期间的重复 toast / 重复 cleanup
    setTimeout(() => { isAuthInvalidHandling = false; }, 500);
  }

  return Promise.reject(new Error(message || "登录已过期"));
};

// 请求拦截器
service.interceptors.request.use(
  (config) => {
    config.headers = config.headers || {};
    config.headers["X-Device-Type"] = "H5";

    // 添加 Token (Bearer格式)
    const token = getToken();
    config._tokenSnapshot = token || "";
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

    // 仅 401 视为登录态失效，403 是权限不足，不应清空登录态
    if (error.response && error.response.status === 401) {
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
