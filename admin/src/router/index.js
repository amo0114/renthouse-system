import { createRouter, createWebHistory } from "vue-router";
import { getToken } from "@/utils/auth";
import NProgress from "nprogress";
import "nprogress/nprogress.css";

NProgress.configure({ showSpinner: false });

// 布局组件
import Layout from "@/layout/index.vue";

const createModuleMeta = (title, icon) => ({ title, icon });
const createPageMeta = (title, icon, extra = {}) => ({ title, icon, ...extra });

// 公开路由（不需要登录）
export const constantRoutes = [
  {
    path: "/login",
    name: "Login",
    component: () => import("@/views/login/index.vue"),
    meta: createPageMeta("登录", undefined, { hidden: true }),
  },
  {
    path: "/redirect/:pathMatch(.*)*",
    name: "Redirect",
    component: () => import("@/views/redirect/index.vue"),
    meta: createPageMeta("重定向", undefined, { hidden: true }),
  },
  {
    path: "/404",
    name: "404",
    component: () => import("@/views/error/404.vue"),
    meta: createPageMeta("404", undefined, { hidden: true }),
  },
];

// 需要登录的路由
export const asyncRoutes = [
  {
    path: "/",
    component: Layout,
    redirect: "/dashboard",
    meta: createModuleMeta("工作台", "DataLine"),
    children: [
      {
        path: "dashboard",
        name: "Dashboard",
        component: () => import("@/views/dashboard/index.vue"),
        meta: createPageMeta("工作台", "DataLine", { affix: true, keepAlive: true }),
      },
    ],
  },
  {
    path: "/user",
    component: Layout,
    redirect: "/user/index",
    meta: createModuleMeta("用户管理", "User"),
    children: [
      {
        path: "index",
        name: "UserList",
        component: () => import("@/views/user/index.vue"),
        meta: createPageMeta("用户列表", "User", { keepAlive: true }),
      },
      {
        path: "detail/:id",
        name: "UserDetail",
        component: () => import("@/views/user/detail.vue"),
        meta: createPageMeta("用户详情", undefined, { hidden: true, activeMenu: "/user/index" }),
      },
    ],
  },
  {
    path: "/house",
    component: Layout,
    redirect: "/house/index",
    meta: createModuleMeta("房源管理", "House"),
    children: [
      {
        path: "index",
        name: "HouseList",
        component: () => import("@/views/house/index.vue"),
        meta: createPageMeta("房源列表", "List", { keepAlive: true }),
      },
      {
        path: "audit",
        name: "HouseAudit",
        component: () => import("@/views/house/audit.vue"),
        meta: createPageMeta("待审核房源", "Document", { keepAlive: true }),
      },
      {
        path: "detail/:id",
        name: "HouseDetail",
        component: () => import("@/views/house/detail.vue"),
        meta: createPageMeta("房源详情", undefined, {
          hidden: true,
          activeMenu: "/house/index",
          noCache: true,
        }),
      },
    ],
  },
  {
    path: "/agreement",
    component: Layout,
    redirect: "/agreement/index",
    meta: createModuleMeta("合同管理", "Document"),
    children: [
      {
        path: "index",
        name: "AgreementList",
        component: () => import("@/views/agreement/index.vue"),
        meta: createPageMeta("合同列表", "Document", { keepAlive: true }),
      },
      {
        path: "detail/:id",
        name: "AgreementDetail",
        component: () => import("@/views/agreement/detail.vue"),
        meta: createPageMeta("合同详情", undefined, {
          hidden: true,
          activeMenu: "/agreement/index",
        }),
      },
    ],
  },
  {
    path: "/bill",
    component: Layout,
    redirect: "/bill/index",
    meta: createModuleMeta("账单管理", "Money"),
    children: [
      {
        path: "index",
        name: "BillList",
        component: () => import("@/views/bill/index.vue"),
        meta: createPageMeta("账单管理", "Money", { keepAlive: true }),
      },
    ],
  },
  {
    path: "/repair",
    component: Layout,
    redirect: "/repair/index",
    meta: createModuleMeta("报修管理", "Tools"),
    children: [
      {
        path: "index",
        name: "RepairList",
        component: () => import("@/views/repair/index.vue"),
        meta: createPageMeta("报修管理", "Tools", { keepAlive: true }),
      },
    ],
  },
  {
    path: "/appointment",
    component: Layout,
    redirect: "/appointment/index",
    meta: createModuleMeta("预约管理", "Calendar"),
    children: [
      {
        path: "index",
        name: "AppointmentList",
        component: () => import("@/views/appointment/index.vue"),
        meta: createPageMeta("预约管理", "Calendar", { keepAlive: true }),
      },
    ],
  },
  {
    path: "/ai",
    component: Layout,
    redirect: "/ai/usage",
    meta: createModuleMeta("AI管理", "Monitor"),
    children: [
      {
        path: "usage",
        name: "AiUsageList",
        component: () => import("@/views/ai/usage/index.vue"),
        meta: createPageMeta("Token账单", "DataAnalysis", { keepAlive: true }),
      },
      {
        path: "moderation",
        name: "AiModerationList",
        component: () => import("@/views/ai/moderation/index.vue"),
        meta: createPageMeta("审核日志", "Aim", { keepAlive: true }),
      },
    ],
  },
  {
    path: "/system",
    component: Layout,
    redirect: "/system/dict",
    meta: createModuleMeta("系统管理", "Setting"),
    children: [
      {
        path: "dict",
        name: "DictList",
        component: () => import("@/views/system/dict/index.vue"),
        meta: createPageMeta("字典管理", "Collection", { keepAlive: true }),
      },
      {
        path: "log",
        name: "LogList",
        component: () => import("@/views/system/log/index.vue"),
        meta: createPageMeta("操作日志", "Tickets", { keepAlive: true }),
      },
    ],
  },
  // 404 必须放在最后
  { path: "/:pathMatch(.*)*", redirect: "/404", meta: { hidden: true } },
];

const router = createRouter({
  history: createWebHistory(),
  routes: [...constantRoutes, ...asyncRoutes],
  scrollBehavior: () => ({ top: 0 }),
});

// 白名单
const whiteList = ["/login", "/404"];

// 路由守卫
router.beforeEach(async (to, from, next) => {
  NProgress.start();

  document.title = `${to.meta.title || ""} - ${import.meta.env.VITE_APP_TITLE}`;

  const hasToken = getToken();

  if (hasToken) {
    if (to.path === "/login") {
      next({ path: "/" });
      NProgress.done();
    } else {
      next();
    }
  } else if (whiteList.includes(to.path) || to.path.startsWith("/redirect/")) {
    next();
  } else {
    next(`/login?redirect=${encodeURIComponent(to.fullPath)}`);
    NProgress.done();
  }
});

router.afterEach(() => {
  NProgress.done();
});

export default router;
