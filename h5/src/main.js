import { createApp } from "vue";
import App from "./App.vue";
import router from "./router";
import pinia from "./stores";

// Vant 相关
import { Lazyload } from "vant";
import "vant/lib/index.css";

// 全局样式
import "@/styles/index.scss";

const app = createApp(App);

app.use(pinia);
app.use(router);
app.use(Lazyload);

app.mount("#app");
