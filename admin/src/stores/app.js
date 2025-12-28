import { defineStore } from "pinia";
import { ref, watch } from "vue";
import { useDark, useToggle } from "@vueuse/core";

export const useAppStore = defineStore("app", () => {
  // 侧边栏折叠状态
  const sidebarCollapsed = ref(false);

  // 暗黑模式 (按照Element Plus官方文档)
  const isDark = useDark({
    selector: "html",
    attribute: "class",
    valueDark: "dark",
    valueLight: "",
  });
  const toggleDark = useToggle(isDark);

  // 标签页
  const visitedViews = ref([]);
  const cachedViews = ref([]);

  // 切换侧边栏
  function toggleSidebar() {
    sidebarCollapsed.value = !sidebarCollapsed.value;
  }

  // 添加访问的视图
  function addVisitedView(view) {
    if (visitedViews.value.some((v) => v.path === view.path)) return;
    visitedViews.value.push({
      name: view.name,
      path: view.path,
      fullPath: view.fullPath,
      title: view.meta?.title || "no-name",
      affix: view.meta?.affix,
    });
  }

  // 添加缓存的视图
  function addCachedView(view) {
    if (cachedViews.value.includes(view.name)) return;
    if (view.meta?.keepAlive) {
      cachedViews.value.push(view.name);
    }
  }

  // 删除访问的视图
  function delVisitedView(view) {
    const index = visitedViews.value.findIndex((v) => v.path === view.path);
    if (index > -1) {
      visitedViews.value.splice(index, 1);
    }
  }

  // 删除缓存的视图
  function delCachedView(view) {
    const index = cachedViews.value.indexOf(view.name);
    if (index > -1) {
      cachedViews.value.splice(index, 1);
    }
  }

  // 删除其他视图
  function delOthersViews(view) {
    visitedViews.value = visitedViews.value.filter(
      (v) => v.affix || v.path === view.path
    );
    cachedViews.value = cachedViews.value.filter((name) => name === view.name);
  }

  // 删除所有视图
  function delAllViews() {
    visitedViews.value = visitedViews.value.filter((v) => v.affix);
    cachedViews.value = [];
  }

  return {
    sidebarCollapsed,
    isDark,
    toggleDark,
    toggleSidebar,
    visitedViews,
    cachedViews,
    addVisitedView,
    addCachedView,
    delVisitedView,
    delCachedView,
    delOthersViews,
    delAllViews,
  };
});
