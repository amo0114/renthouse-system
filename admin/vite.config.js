import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
import path from "path";

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "src"),
    },
  },
  css: {
    preprocessorOptions: {
      scss: {
        additionalData: `@use "@/styles/variables.scss" as *;`,
      },
    },
  },
  server: {
    port: 3000,
    host: true,
    proxy: {
      "/api": {
        target: "http://192.168.0.115:8080",
        changeOrigin: true,
        // 去掉 /api 前缀，让后端收到 /auth/login 等真实路径
        rewrite: (path) => path.replace(/^\/api/, ""),
      },
    },
  },
});
