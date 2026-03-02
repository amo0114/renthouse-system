# 高德地图能力接入可执行技术计划 V1

## 1. 背景与当前需求复述
当前项目（`rentHouse-admin-h5-backend`）已完成首页部分改造，但首页左上角“区域选择”仍未落地，且后续会在找房、房源详情、发布房源等场景使用地图能力。  
目标是在不破坏现有架构（Vue3 + Vant + Pinia + Spring Boot + MyBatis-Plus）的前提下，引入高德地图能力，先实现可用，再逐步增强。

## 2. 方案选型（2~3个可行方案）
### 方案 A：前端直连高德 REST + JSAPI
- 优点：开发速度快，改动小。
- 缺点：Key 暴露风险高，限流和监控难做，后续治理成本高。
- 适用：临时演示、POC。

### 方案 B：后端代理高德 REST + 前端地图渲染（推荐）
- 优点：Key 不暴露；可统一缓存、限流、熔断；接口契约稳定，前端可平滑演进。
- 缺点：后端新增模块与维护成本略增。
- 适用：当前项目的持续迭代场景。

### 方案 C：仅做行政区选择（不做地图展示）
- 优点：最快上线，学习成本最低。
- 缺点：无法支撑“附近找房/地图找房/发布选点”。
- 适用：短期应急。

### 推荐默认
推荐采用 **方案 B**。原因：符合现有后端主导架构，长期可控，且能覆盖后续地图相关需求。

## 3. 建设目标
### 3.1 业务目标
- 首页左上角支持“城市/区域选择”，并驱动房源列表筛选。
- 发布房源支持地址转坐标，提交经纬度，支持地图确认点位。
- 为后续“地图找房/附近排序”预留统一能力。

### 3.2 技术目标
- 地图能力统一收口到后端 `/map/*` 接口。
- 前端城市状态统一存储（Pinia + 持久化）。
- 地图能力分阶段交付，保障每阶段可独立上线。

## 4. 影响模块
### 前端 H5
- `h5/src/stores/city.js`
- `h5/src/views/home/index.vue`
- 新增：`h5/src/views/city/select.vue`
- `h5/src/views/house/list.vue`
- `h5/src/views/landlord/publish.vue`
- `h5/src/router/index.js`
- 新增：`h5/src/api/map.js`

### 后端
- 新增 `modules/map`（controller/service/client/dto/vo）
- 复用 `common/config/AmapProperties.java`
- 可能扩展：
  - `modules/house/dto/HousePublishDTO.java`
  - `modules/house/dto/HouseFormDTO.java`
  - `modules/house/service/impl/HouseServiceImpl.java`

### 数据库
- 可选增强字段（V1.1）：`city_adcode`、`district_adcode`
- 现有 `house.longitude` / `house.latitude` 使用与回填策略

## 5. 分阶段执行计划（可直接排期）
## 阶段 0：准备与校验（0.5 天）
- 开通高德应用，配置 Web 服务 Key。
- 明确环境变量：`AMAP_API_KEY`（dev/test/prod）。
- 后端补充配置检查（启动时校验 key 非默认值）。
- 输出：环境准备清单 + 配置项说明。

## 阶段 1：首页城市/区域选择可用（1~1.5 天）
### 前端
- 扩展 `city store` 字段：
  - `cityName`, `cityAdcode`, `districtName`, `districtAdcode`, `centerLng`, `centerLat`, `source`
- 增加持久化（localStorage）。
- `home/index.vue`：左上角点击跳转 `city/select` 页面。
- 新建 `city/select.vue`：
  - 热门城市
  - 最近选择
  - 行政区联动选择
  - 关键词联想（调用 `/map/tips`）

### 后端
- 新增接口：
  - `GET /map/district/tree?keywords=北京&subdistrict=2`
  - `GET /map/tips?keywords=望京&city=110000&cityLimit=true`
- 服务端缓存：
  - 行政区树：24h
  - 输入提示：5~10min

### 验收标准
- 首页城市展示为用户已选城市。
- 切换城市后进入 `/house` 可带上筛选参数且结果变化。

## 阶段 2：发布房源地图选点（1.5~2 天）
### 前端
- `landlord/publish.vue` 增加：
  - “地图选点”入口
  - 地址输入后调用 `/map/geocode`
  - 点位确认后写入 `longitude/latitude`
- 提交 payload 增加 `longitude`、`latitude`（若后端 DTO 已支持则直接提交）。

### 后端
- 新增接口：
  - `GET /map/geocode?address=...&city=...`
  - `GET /map/regeo?lng=...&lat=...`
- `HousePublishDTO/HouseFormDTO` 增加经纬度字段校验（可选：允许为空并做兜底）。
- `HouseServiceImpl` 持久化经纬度，详情查询原样返回。

### 验收标准
- 发布页能从地址定位到点位。
- 发布后房源详情可看到有效经纬度（非空、范围合法）。

## 阶段 3：找房页地图能力增强（2 天）
### 前端
- `house/list.vue` 增加“地图模式”开关（列表/地图切换）。
- 地图模式下展示房源点位，点击 marker 打开卡片并可跳详情。

### 后端
- V1 先复用分页接口 + 城市/区域过滤。
- V1.1 再新增：
  - `GET /house/nearby?lng=&lat=&radius=&cursor=&size=`

### 验收标准
- 1000 套压测数据下，地图模式可用，交互不卡死（首屏可见 marker 分批加载）。

## 6. 接口契约草案（V1）
## 6.1 地图聚合接口（后端对前端）
### `GET /map/district/tree`
- Query:
  - `keywords` string（城市名或 adcode）
  - `subdistrict` int（默认 2）
- Response（示例）:
```json
{
  "code": 200,
  "data": {
    "name": "北京市",
    "adcode": "110000",
    "center": {"lng": 116.405285, "lat": 39.904989},
    "children": []
  }
}
```

### `GET /map/tips`
- Query:
  - `keywords` string（必填）
  - `city` string（可选，建议 adcode）
  - `cityLimit` boolean（默认 true）
- Response：候选地点列表（name/address/adcode/location）

### `GET /map/geocode`
- Query: `address`, `city`
- Response：标准化地址 + 坐标

### `GET /map/regeo`
- Query: `lng`, `lat`
- Response：逆地理地址 + 行政区信息

## 6.2 房源发布扩展（若启用）
### `POST /house/publish`
- 新增字段：
  - `longitude` decimal(10,6)
  - `latitude` decimal(10,6)

## 7. 数据与索引建议
## 7.1 短期（V1）
- 使用现有 `house.longitude` / `house.latitude`，新增写入链路与校验。
- 校验规则：
  - `longitude` 在 `[-180, 180]`
  - `latitude` 在 `[-90, 90]`

## 7.2 中期（V1.1）
- `house` 表新增：
  - `city_adcode` varchar(16)
  - `district_adcode` varchar(16)
- 新增组合索引：
  - `(status, city, district, id)`
  - 若近邻检索上线，再评估地理索引方案。

## 8. 非功能要求
- 安全：
  - 前端不直接暴露 Web 服务 Key。
  - Key 按环境隔离；白名单配置（域名/IP）按环境分开。
- 稳定性：
  - 高德调用超时 3~5s，重试 1~2 次（幂等接口）。
  - 对高频查询加 Redis 缓存，防止外部接口抖动放大。
- 可观测：
  - 记录 map 接口耗时、成功率、外部错误码。

## 9. 风险与应对
- 风险 1：行政区名称不统一（例如“北京” vs “北京市”）
  - 应对：统一 adcode 为主键，名称仅展示。
- 风险 2：历史房源缺坐标
  - 应对：夜间批任务按地址回填 geocode，失败记录人工复核。
- 风险 3：地图 SDK 首屏体积增大
  - 应对：地图页路由懒加载，列表默认仍为文本流。
- 风险 4：高德配额触顶
  - 应对：服务端缓存 + 降级（仅行政区本地数据）。

## 10. 测试计划
## 10.1 前端
- 城市切换后刷新、回退、重新登录场景状态一致。
- 发布页地址定位、手动拖点、提交后详情回显。
- 列表/地图切换时分页状态不互相污染。

## 10.2 后端
- map 接口单元测试：参数校验、超时重试、错误码映射。
- 集成测试：`/map/*` 到高德网关（mock + dev 真调用）。
- 回归测试：房源发布、房源详情、列表分页。

## 11. 里程碑与工时建议
- M1（阶段 0 + 阶段 1）：2 天
- M2（阶段 2）：2 天
- M3（阶段 3）：2 天
- 总计：6 天（1 人，含联调与回归）

## 12. 本计划信息来源与可信度
- 项目本地代码（高可信）：
  - `h5/src/stores/city.js`
  - `h5/src/views/home/index.vue`
  - `h5/src/views/landlord/publish.vue`
  - `backend/src/main/resources/application.yml`
  - `backend/src/main/java/com/snowvictor/renthousebackend/common/config/AmapProperties.java`
  - `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/entity/House.java`
- 外部资料（高可信，官方文档路径）：
  - 高德 Web 服务文档总览（amap apifox）
  - 行政区域查询/输入提示/地理编码接口文档（amap apifox）
- 未完全在线验证项（中可信）：
  - 高德控制台界面路径、部分页面实时可达性（受抓取限制），上线前需人工复核。

---

## 13. 待你确认的决策项（执行前）
- 是否确定采用方案 B（后端代理）作为正式实现路线。
- 发布页经纬度字段是否设为必填（推荐：V1 可选，V1.1 必填）。
- 阶段 3 是否进入本轮迭代，还是先完成阶段 1 + 阶段 2。

## 14. 实施记录（2026-02-20）
### 已完成（阶段 1）
- 后端新增地图聚合接口：
  - `GET /map/district/tree`
  - `GET /map/tips`
- 后端接入高德 REST 代理并增加 Redis 缓存（行政区/输入提示）。
- 房源用户端分页查询新增 `city` 筛选字段并接入查询条件与第一页缓存 key。
- 前端新增城市选择页：`/city/select`，支持热门城市、区域选择、输入提示联想。
- 前端 `city store` 升级为结构化状态并持久化（`city/district/adcode/center`）。
- 首页左上角入口改为跳转城市选择页；首页跳转房源列表时自动带 `city/area`。
- 房源列表页接入城市筛选参数，并将区域选项改为按当前城市动态加载。

### 待联调确认
- 后端服务运行环境需配置 `AMAP_API_KEY` 且可访问高德接口。
- 当前开发容器未提供 Java 运行时，本次未完成后端编译验证，仅完成前端构建验证。

### 增量实现（2026-02-20-定位）
- 后端新增 `GET /map/regeo`，用于经纬度逆地理编码（返回城市、区、POI、地址）。
- 前端城市选择页接入浏览器定位能力，点击“重新定位”后调用 `/map/regeo` 写入城市状态。
- 城市状态新增 `poiName/displayName/locating/locSource`，首页左上角优先展示具体 POI 名称。
