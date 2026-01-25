import axios from "axios";
import { showToast } from "vant";
import { getToken, removeToken } from "./auth";
import router from "@/router";
import { useUserStore } from "@/stores/user";

// 创建 axios 实例
const service = axios.create({
  baseURL: import.meta.env.VITE_APP_BASE_API,
  timeout: 15000,
});

// 是否正在刷新 token
let isRefreshing = false;
// 重试队列，每一项将是一个待执行的函数形式
let requests = [];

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
      // 401 未登录
      if (res.code === 401) {
        // 如果是登录接口本身返回401，说明账号密码错误，不需要跳转
        if (response.config.url.includes('/login')) {
           return Promise.reject(new Error(res.message || "账号或密码错误"));
        }
        
        // 尝试刷新 Token
        const userStore = useUserStore();
        const config = response.config;

        if (!isRefreshing) {
          isRefreshing = true;
          return userStore.refreshToken()
            .then((res) => {
              // 刷新成功，执行队列中的请求
              requests.forEach((cb) => cb(res.token));
              requests = [];
              // 重试当前请求
              config.headers["Authorization"] = `Bearer ${res.token}`;
              return service(config);
            })
            .catch((err) => {
              // 刷新失败，清空队列，跳转登录
              requests.forEach((cb) => cb(null)); // 也可以传 error 让它们失败
              requests = [];
              removeToken();
              if (router.currentRoute.value.path !== "/login") {
                router.push("/login");
              }
              return Promise.reject(new Error("登录已过期"));
            })
            .finally(() => {
              isRefreshing = false;
            });
        } else {
          // 正在刷新，将请求存入队列
          return new Promise((resolve) => {
            requests.push((token) => {
              if (token) {
                config.headers["Authorization"] = `Bearer ${token}`;
                resolve(service(config));
              } else {
                // 刷新失败，这里的 Promise 也应该 reject，但为了简单暂不处理复杂 catch
                resolve(Promise.reject(new Error("Token刷新失败"))); 
              }
            });
          });
        }
      }

      showToast(res.message || "请求失败");
      return Promise.reject(new Error(res.message || "请求失败"));
    }

    return res;
  },
  (error) => {
    console.error("请求错误:", error);
    
    // 处理 HTTP 状态码 401 的情况 (部分后端可能直接返回 HTTP 401 而不是 JSON code 401)
    if (error.response && error.response.status === 401) {
        if (error.config.url && error.config.url.includes('/login')) {
             return Promise.reject(new Error("账号或密码错误"));
        }
        
        // 同样的刷新逻辑
        const userStore = useUserStore();
        const config = error.config;
        
        if (!isRefreshing) {
          isRefreshing = true;
          return userStore.refreshToken()
            .then((res) => {
               requests.forEach((cb) => cb(res.token));
               requests = [];
               config.headers["Authorization"] = `Bearer ${res.token}`;
               return service(config);
            })
            .catch((err) => {
               requests = [];
               removeToken();
               if (router.currentRoute.value.path !== "/login") {
                 router.push("/login");
               }
               return Promise.reject(new Error("登录已过期"));
            })
            .finally(() => {
              isRefreshing = false;
            });
        } else {
          return new Promise((resolve) => {
            requests.push((token) => {
              if (token) {
                config.headers["Authorization"] = `Bearer ${token}`;
                resolve(service(config));
              } else {
                resolve(Promise.reject(new Error("Token刷新失败")));
              }
            });
          });
        }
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
