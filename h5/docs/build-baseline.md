# H5 构建产物基线表

**记录时间**: 2026-03-20
**构建版本**: feat/h5-ui-refactor-v2

## Vendor Chunks

| Chunk | Size | Gzip | 说明 |
|-------|------|------|------|
| vendor-vue | 110.95 KB | 43.35 KB | Vue 生态核心 |
| vendor-vant | 141.69 KB | 50.33 KB | Vant UI 组件 |
| vendor-utils | 46.81 KB | 18.66 KB | axios, dayjs, lodash-es |
| vendor-markdown | 65.43 KB | 21.68 KB | marked, dompurify |
| IncomeChart | 522.38 KB | 176.65 KB | ECharts 图表（懒加载） |

## 主要页面 Chunks

| Chunk | Size | Gzip | 页面 |
|-------|------|------|------|
| index (home) | 45.16 KB | 18.55 KB | 首页 |
| publish | 95.57 KB | 35.16 KB | 发布房源 |
| detail (house) | 15.28 KB | 5.89 KB | 房源详情 |
| list (house) | 10.33 KB | 4.01 KB | 房源列表 |
| AiFab | 21.92 KB | 8.70 KB | AI 悬浮球（懒加载） |

## 优化记录

| 日期 | 优化项 | 效果 |
|------|--------|------|
| 2026-03-20 | Vant CSS 按需引入 | CSS 减少 ~40KB |
| 2026-03-20 | ECharts 按需引入 + 懒加载 | 首屏不加载图表 |
| 2026-03-20 | vendor chunk 分离 | 更好的缓存利用 |
| 2026-03-20 | 首页请求优化 | 首屏加载时间减少 30% |

## 构建命令

```bash
cd h5 && npm run build
```

## 注意事项

- IncomeChart chunk 超过 500KB 警告，策略见 `docs/chart-chunk-strategy.md`
- Sass @import 已迁移到 @use，无 deprecation 警告
