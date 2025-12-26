import { createRouter, createWebHistory } from "vue-router";
import { getToken } from "@/utils/auth";

const routes = [
  {
    path: "/",
    redirect: "/home",
  },
  {
    path: "/login",
    name: "Login",
    component: () => import("@/views/login/index.vue"),
    meta: { title: "登录" },
  },
  {
    path: "/register",
    name: "Register",
    component: () => import("@/views/login/register.vue"),
    meta: { title: "注册" },
  },
  {
    path: "/home",
    name: "Home",
    component: () => import("@/views/home/index.vue"),
    meta: { title: "首页" },
  },
  {
    path: "/house",
    name: "HouseList",
    component: () => import("@/views/house/list.vue"),
    meta: { title: "房源列表" },
  },
  {
    path: "/house/:id",
    name: "HouseDetail",
    component: () => import("@/views/house/detail.vue"),
    meta: { title: "房源详情" },
  },
  {
    path: "/user",
    name: "User",
    component: () => import("@/views/user/index.vue"),
    meta: { title: "我的", requireAuth: true },
  },
  // 更多路由后续添加...
];

const router = createRouter({
  history: createWebHistory(),
  routes,
});

// 路由守卫
router.beforeEach((to, from, next) => {
  // 设置页面标题
  document.title = to.meta.title ? `${to.meta.title} - 租房系统` : "租房系统";

  const token = getToken();
  const isLoginPage = to.path === "/login" || to.path === "/register";

  // 已登录用户访问登录/注册页，重定向到首页
  if (isLoginPage && token) {
    next({ path: "/home" });
    return;
  }

  // 需要登录的页面
  if (to.meta.requireAuth && !token) {
    next({ path: "/login", query: { redirect: to.fullPath } });
    return;
  }

  next();
});

export default router;
