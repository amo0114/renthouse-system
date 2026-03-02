import { createRouter, createWebHistory } from "vue-router";
import { getToken } from "@/utils/auth";
import { ElMessage } from "element-plus";
import NProgress from "nprogress";
import "nprogress/nprogress.css";

NProgress.configure({ showSpinner: false });

// 布局组件
import Layout from "@/layout/index.vue";

// 公开路由（不需要登录）
export const constantRoutes = [
  {
    path: "/login",
    name: "Login",
    component: () => import("@/views/login/index.vue"),
    meta: { title: "登录", hidden: true },
  },
  {
    path: "/404",
    name: "404",
    component: () => import("@/views/error/404.vue"),
    meta: { title: "404", hidden: true },
  },
];

// 需要登录的路由
export const asyncRoutes = [
  {
    path: "/",
    component: Layout,
    redirect: "/dashboard",
    children: [
      {
        path: "dashboard",
        name: "Dashboard",
        component: () => import("@/views/dashboard/index.vue"),
        meta: { title: "数据大盘", icon: "DataLine", affix: true },
      },
    ],
  },
  {
    path: "/user",
    component: Layout,
    redirect: "/user/index",
    meta: { title: "用户管理", icon: "User" },
    children: [
      {
        path: "index",
        name: "UserList",
        component: () => import("@/views/user/index.vue"),
        meta: { title: "用户列表", icon: "User" },
      },
      {
        path: "detail/:id",
        name: "UserDetail",
        component: () => import("@/views/user/detail.vue"),
        meta: { title: "用户详情", hidden: true, activeMenu: "/user/index" },
      },
    ],
  },
  {
    path: "/house",
    component: Layout,
    redirect: "/house/index",
    meta: { title: "房源管理", icon: "House" },
    children: [
      {
        path: "index",
        name: "HouseList",
        component: () => import("@/views/house/index.vue"),
        meta: { title: "房源列表", icon: "List" },
      },
      {
        path: "audit",
        name: "HouseAudit",
        component: () => import("@/views/house/audit.vue"),
        meta: { title: "待审核房源", icon: "Document" },
      },
      {
        path: "detail/:id",
        name: "HouseDetail",
        component: () => import("@/views/house/detail.vue"),
        meta: { title: "房源详情", hidden: true, activeMenu: "/house/index", noCache: true },
      },
    ],
  },
  {
    path: "/agreement",
    component: Layout,
    redirect: "/agreement/index",
    meta: { title: "合同管理", icon: "Document" },
    children: [
      {
        path: "index",
        name: "AgreementList",
        component: () => import("@/views/agreement/index.vue"),
        meta: { title: "合同列表", icon: "Document" },
      },
      {
        path: "detail/:id",
        name: "AgreementDetail",
        component: () => import("@/views/agreement/detail.vue"),
        meta: {
          title: "合同详情",
          hidden: true,
          activeMenu: "/agreement/index",
        },
      },
    ],
  },
  {
    path: "/bill",
    component: Layout,
    redirect: "/bill/index",
    children: [
      {
        path: "index",
        name: "BillList",
        component: () => import("@/views/bill/index.vue"),
        meta: { title: "账单管理", icon: "Money" },
      },
    ],
  },
  {
    path: "/repair",
    component: Layout,
    redirect: "/repair/index",
    children: [
      {
        path: "index",
        name: "RepairList",
        component: () => import("@/views/repair/index.vue"),
        meta: { title: "报修管理", icon: "Tools" },
      },
    ],
  },
  {
    path: "/appointment",
    component: Layout,
    redirect: "/appointment/index",
    children: [
      {
        path: "index",
        name: "AppointmentList",
        component: () => import("@/views/appointment/index.vue"),
        meta: { title: "预约管理", icon: "Calendar" },
      },
    ],
  },
  {
    path: "/system",
    component: Layout,
    redirect: "/system/dict",
    meta: { title: "系统管理", icon: "Setting" },
    children: [
      {
        path: "dict",
        name: "DictList",
        component: () => import("@/views/system/dict/index.vue"),
        meta: { title: "字典管理", icon: "Collection" },
      },
      {
        path: "log",
        name: "LogList",
        component: () => import("@/views/system/log/index.vue"),
        meta: { title: "操作日志", icon: "Tickets" },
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
  } else {
    if (whiteList.includes(to.path)) {
      next();
    } else {
      next(`/login?redirect=${to.path}`);
      NProgress.done();
    }
  }
});

router.afterEach(() => {
  NProgress.done();
});

export default router;
