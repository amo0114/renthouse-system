import { createApp } from "vue";
import { createPinia } from "pinia";
import ElementPlus from "element-plus";
import zhCn from "element-plus/dist/locale/zh-cn.mjs";
import * as ElementPlusIconsVue from "@element-plus/icons-vue";

import App from "./App.vue";
import router from "./router";

// 全局组件
import DictSelect from "@/components/DictSelect/index.vue";
import DictTag from "@/components/DictTag/index.vue";

// 样式
import "element-plus/dist/index.css";
import "element-plus/theme-chalk/dark/css-vars.css";
import "@/styles/index.scss";

const app = createApp(App);

// 注册所有 Element Plus 图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component);
}

// 注册全局字典组件
app.component("DictSelect", DictSelect);
app.component("DictTag", DictTag);

app.use(createPinia());
app.use(router);
app.use(ElementPlus, {
  locale: zhCn,
  size: "default",
});

app.mount("#app");
