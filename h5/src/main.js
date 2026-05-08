import { createApp } from "vue";
import App from "./App.vue";
import router from "./router";
import pinia from "./stores";
import { installRuntimeRecovery } from "@/utils/runtimeRecovery";

// Vant 相关
import { Lazyload } from "vant";
// 显式引入函数式组件样式，防止被 tree-shaking 忽略或加载失败
import "vant/es/toast/style";
import "vant/es/dialog/style";
import "vant/es/notify/style";
import "vant/es/image-preview/style";

// 全局样式
import "@/styles/index.scss";
import "@/assets/iconfont/iconfont.css";

const app = createApp(App);
installRuntimeRecovery(app, router);

app.use(pinia);
app.use(router);
app.use(Lazyload);

app.mount("#app");
