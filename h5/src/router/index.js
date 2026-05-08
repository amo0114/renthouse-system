import { createRouter, createWebHistory } from "vue-router";
import { getToken } from "@/utils/auth";
import { useUserStore } from "@/stores/user";
import { showToast, closeToast } from "vant";

// 布局组件
import MainLayout from "@/layouts/MainLayout.vue";

const routes = [
  {
    path: "/",
    redirect: "/home",
  },
  // 登录注册页面（无底部导航）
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
  // 主布局页面（有底部导航）
  {
    path: "/",
    component: MainLayout,
    children: [
      {
        path: "home",
        name: "Home",
        component: () => import("@/views/home/index.vue"),
        meta: { title: "首页", showAiFab: true },
      },
      {
        path: "house",
        name: "HouseList",
        component: () => import("@/views/house/list.vue"),
        meta: { title: "房源列表", showAiFab: true },
      },
      {
        path: "message",
        name: "Message",
        component: () => import("@/views/message/index.vue"),
        meta: {
          title: "消息",
          requireAuth: true
        },
      },
      {
        path: "user",
        name: "User",
        component: () => import("@/views/user/index.vue"),
        meta: { title: "我的", requireAuth: true },
      },
    ],
  },
  // 房源详情（无底部导航）
  {
    path: "/house/:id",
    name: "HouseDetail",
    component: () => import("@/views/house/detail.vue"),
    meta: { title: "房源详情" },
  },
  // 城市选择（无底部导航）
  {
    path: "/city/select",
    name: "CitySelect",
    component: () => import("@/views/city/select.vue"),
    meta: { title: "选择城市" },
  },
  // 租房须知详情（无底部导航）
  {
    path: "/guide/:id",
    name: "GuideDetail",
    component: () => import("@/views/guide/detail.vue"),
    meta: { title: "租房须知详情" },
  },
  // 聊天页面（无底部导航）
  {
    path: "/message/chat",
    name: "MessageChat",
    component: () => import("@/views/message/chat.vue"),
    meta: {
      title: "聊天",
      requireAuth: true
    },
  },
  // 用户相关页面（无底部导航）
  {
    path: "/user/settings",
    name: "UserSettings",
    component: () => import("@/views/user/Settings.vue"),
    meta: { title: "个人信息", requireAuth: true },
  },
  {
    path: '/user/history',
    name: 'UserHistory',
    component: () => import('@/views/user/history.vue'),
    meta: {
      title: '浏览历史',
      requireAuth: true,
    }
  },
  {
    path: '/user/help',
    name: 'UserHelp',
    component: () => import('@/views/user/Help.vue'),
    meta: { title: '帮助中心' }
  },
  {
    path: '/user/about',
    name: 'UserAbout',
    component: () => import('@/views/user/About.vue'),
    meta: { title: '关于我们' }
  },
  {
    path: '/user/feedback',
    name: 'UserFeedback',
    component: () => import('@/views/user/Feedback.vue'),
    meta: { title: '意见反馈', requireAuth: true }
  },
  // 租客相关页面（无底部导航）
  {
    path: '/user/collection',
    name: 'UserCollection',
    component: () => import('@/views/user/collection.vue'),
    meta: {
      title: '我的收藏',
      requireAuth: true,
    }
  },
  {
    path: '/user/message',
    name: 'UserMessage',
    component: () => import('@/views/user/message.vue'),
    meta: {
      title: '消息通知',
      requireAuth: true
    }
  },
  {
    path: '/user/appointments',
    name: 'MyAppointment',
    component: () => import('@/views/appointment/MyList.vue'),
    meta: {
      title: '我的预约',
      requireAuth: true
    }
  },
  {
    path: '/user/agreements',
    name: 'MyAgreement',
    component: () => import('@/views/agreement/MyList.vue'),
    meta: { title: '我的合同', requireAuth: true }
  },
  {
    path: '/user/myRent',
    name: 'MyRent',
    component: () => import('@/views/user/myRent.vue'),
    meta: { title: '我的租住', requireAuth: true }
  },
  // 房东相关页面（无底部导航）
  {
    path: '/landlord/publish',
    name: 'LandlordPublish',
    component: () => import('@/views/landlord/publish/index.vue'),
    meta: {
      title: '发布房源',
      requireAuth: true,
      roles: [2]
    }
  },
  {
    path: '/landlord/houses',
    name: 'LandlordHouses',
    component: () => import('@/views/landlord/houses.vue'),
    meta: {
      title: '我的房源',
      requireAuth: true,
      roles: [2]
    }
  },
  {
    path: '/landlord/appointments',
    name: 'LandlordAppointment',
    component: () => import('@/views/appointment/LandlordList.vue'),
    meta: {
      title: '预约管理',
      requireAuth: true,
      roles: [2]
    }
  },
  // 预约相关（无底部导航）
  {
    path: '/appointment/create/:houseId',
    name: 'AppointmentCreate',
    component: () => import('@/views/appointment/Create.vue'),
    meta: {
      title: '预约看房',
      requireAuth: true
    }
  },
  {
    path: '/appointment/detail/:id',
    name: 'AppointmentDetail',
    component: () => import('@/views/appointment/Detail.vue'),
    meta: {
      title: '预约详情',
      requireAuth: true
    }
  },
  // 合同相关（无底部导航）
  {
    path: '/agreement/create/:houseId',
    name: 'AgreementCreate',
    component: () => import('@/views/agreement/Create.vue'),
    meta: { title: '申请签约', requireAuth: true }
  },
  {
    path: '/agreement/detail/:id',
    name: 'AgreementDetail',
    component: () => import('@/views/agreement/Detail.vue'),
    meta: { title: '合同详情', requireAuth: true }
  },
  // 账单相关（无底部导航）
  {
    path: '/bill/list',
    name: 'BillList',
    component: () => import('@/views/bill/list.vue'),
    meta: {
      title: '我的账单',
      requireAuth: true
    }
  },
  {
    path: '/bill/receipt',
    name: 'BillReceipt',
    component: () => import('@/views/bill/receipt.vue'),
    meta: {
      title: '收款明细',
      requireAuth: true
    }
  },
  {
    path: '/bill/income',
    name: 'IncomeStats',
    component: () => import('@/views/bill/income.vue'),
    meta: {
      title: '收入统计',
      requireAuth: true,
      roles: [2]
    }
  },
  // 报修相关（无底部导航）
  {
    path: '/repair/list',
    name: 'RepairList',
    component: () => import('@/views/repair/list.vue'),
    meta: {
      title: '报修管理',
      requireAuth: true
    }
  },
  {
    path: '/repair/apply',
    name: 'RepairApply',
    component: () => import('@/views/repair/apply.vue'),
    meta: {
      title: '发起报修',
      requireAuth: true
    }
  },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition;
    }
    return { left: 0, top: 0 };
  },
});

// 路由守卫
router.beforeEach(async (to, from, next) => {
  // 切换页面时，清除所有 Toast（避免"收藏成功"带到下一页）
  closeToast();

  // 设置页面标题
  document.title = to.meta.title ? `${to.meta.title} - 租房系统` : "租房系统";

  const token = getToken();
  const userStore = useUserStore();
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

  // 权限校验
  if (token && to.meta.roles) {
    let role = Number(userStore.userRole);

    // 首次进入角色页时，如果本地用户信息尚未恢复，先补拉一次，避免误判回首页
    if (!role) {
      try {
        const userInfo = await userStore.getUserInfo();
        role = Number(userInfo?.role);
      } catch (error) {
        next({ path: "/login", query: { redirect: to.fullPath } });
        return;
      }
    }

    if (!to.meta.roles.includes(role)) {
      showToast('暂无权限访问该页面');
      next({ path: "/home" });
      return;
    }
  }

  next();
});

export default router;
