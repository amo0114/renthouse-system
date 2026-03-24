import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
import { resolve } from "path";

// Vant 按需导入
import AutoImport from "unplugin-auto-import/vite";
import Components from "unplugin-vue-components/vite";
import { VantResolver } from "@vant/auto-import-resolver";

export default defineConfig({
  // Avoid cross-OS stale prebundle paths when the same repo is opened from
  // WSL (/mnt/...) and Windows (E:/...). Vite caches absolute paths.
  cacheDir: resolve(__dirname, `node_modules/.vite-${process.platform}`),

  plugins: [
    vue(),
    // 自动导入 API
    AutoImport({
      imports: ["vue", "vue-router", "pinia"],
      dts: "src/auto-imports.d.ts",
    }),
    // 自动导入组件
    Components({
      resolvers: [
        VantResolver()
      ],
      dts: "src/components.d.ts",
    }),
  ],

  resolve: {
    alias: {
      "@": resolve(__dirname, "src"),
    },
  },

  server: {
    port: 5173,
    host: true,
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ""),
        configure: (proxy) => {
          // SSE 流式接口：去掉压缩头，防止后端返回 gzip 导致代理层缓冲
          proxy.on("proxyReq", (proxyReq, req) => {
            if (req.url?.includes("/ai/stream")) {
              proxyReq.removeHeader("Accept-Encoding");
            }
          });
          proxy.on("proxyRes", (proxyRes, req) => {
            if (req.url?.includes("/ai/stream")) {
              proxyRes.headers["cache-control"] = "no-cache";
              proxyRes.headers["x-accel-buffering"] = "no";
            }
          });
        },
      },
      "/ws": {
        target: "ws://localhost:8080",
        changeOrigin: true,
        ws: true,
      },
    },
  },

  css: {
    preprocessorOptions: {
      scss: {
        additionalData: `@use "@/styles/variables" as *;\n@use "@/styles/tap-target" as *;`,
      },
    },
  },

  build: {
    target: 'es2015',
    chunkSizeWarningLimit: 800,
    rollupOptions: {
      output: {
        manualChunks: {
          'vendor-vue': ['vue', 'vue-router', 'pinia'],
          'vendor-vant': ['vant', '@vant/auto-import-resolver'],
          'vendor-utils': ['axios', 'dayjs', 'lodash-es'],
          'vendor-markdown': ['marked', 'dompurify']
        }
      }
    }
  }
});
