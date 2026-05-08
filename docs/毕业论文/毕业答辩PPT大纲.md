# 基于SpringBoot的房屋租赁系统毕业答辩PPT大纲

## 使用说明

- 适用课题：`基于SpringBoot的房屋租赁系统的设计与实现`
- 建议总时长：`10分钟左右`
- 建议分配：`PPT讲解 6~7 分钟`，`系统演示 3~4 分钟`
- 建议页数：`8页`
- 讲解原则：`少讲实现细节，多讲业务闭环、架构设计、核心亮点和实际效果`

---

## 第1页 封面与课题介绍

### PPT标题建议

`基于SpringBoot的房屋租赁系统的设计与实现`

### 页面内容

- 学校、学院、专业、姓名、学号、指导老师
- 课题名称
- 一句话简介：
  `本系统面向租客、房东和管理员三类角色，完成房源发布、预约看房、合同签署、账单管理和报修处理等租赁闭环业务。`

### 讲解要点

- 本课题不是单纯的房源展示系统，而是一个覆盖“找房、预约、签约、履约、租后服务”的完整租赁系统。
- 系统面向三类角色设计：
  `租客`、`房东`、`管理员`。
- 我的工作重点是把核心业务流程落地到实际系统中，并保证关键状态能够稳定流转。

### 建议配图

- 系统首页截图，或论文中的系统总体架构缩略图

### 可直接说的话

`各位老师好，我的毕业设计题目是《基于SpringBoot的房屋租赁系统的设计与实现》。本系统主要面向租客、房东和管理员三类角色，围绕房源、预约、合同、账单和报修，完成一个较完整的租赁业务闭环。`

---

## 第2页 研究背景与意义

### PPT标题建议

`研究背景与意义`

### 页面内容

- 传统租房流程存在的问题：
  - 房源信息分散
  - 预约、签约、账单等流程割裂
  - 租后服务缺少统一管理
  - 业务状态依赖人工跟进，容易出错
- 政策和行业背景：
  - 住房租赁市场逐步规范化、数字化
  - 对真实房源、实名签约、流程留痕提出更高要求
- 本课题目标：
  - 构建面向多角色的房屋租赁业务闭环系统
  - 提升流程协同效率和状态管理能力

### 讲解要点

- 这页重点讲“为什么做”，不要讲太细。
- 论文中明确指出，传统模式在房源发布、预约看房、合同流转、账单处理和租后服务等环节存在信息分散与流程断裂问题。
- 本系统的意义不只是实现几个页面，而是把这些分散环节整合为可管理、可追踪、可验证的完整流程。

### 建议配图

- 可自制一张“传统租房痛点 -> 系统解决方案”的对比图
- 也可以放论文第 1 章中的研究背景关键词

### 可直接说的话

`本课题的研究背景主要来自当前住房租赁业务中的几个实际问题：一是信息分散，二是流程割裂，三是签约后的履约和租后服务缺少统一管理。因此，我希望设计一个覆盖房源、预约、合同、账单和报修的系统，把传统租房场景中的关键流程形成闭环。`

---

## 第3页 主要开发技术与系统架构

### PPT标题建议

`主要开发技术与系统架构`

### 页面内容

- 前端技术：
  - `Vue`
  - `Vant`（H5端）
  - `Element Plus`（Admin端）
  - `Vite`
- 后端技术：
  - `SpringBoot`
  - `MyBatis-Plus`
  - `Sa-Token`
- 数据与基础设施：
  - `MySQL`
  - `Redis`
  - `RabbitMQ`
  - `XXL-JOB`
  - `MinIO`
- 扩展能力：
  - `高德地图`
  - `Spring AI`

### 架构说明

- 采用 `前后端分离 B/S 架构`
- `H5端` 面向租客和房东
- `Admin后台` 面向管理员
- `SpringBoot 后端` 统一处理认证、业务规则和数据访问
- 数据层与基础设施共同支撑缓存、消息、文件和定时补偿

### 讲解要点

- 我采用的是模块化单体架构，而不是微服务。
- 原因是本课题规模适中，且合同、房源、预约、账单之间状态关联较强，单体架构更便于控制一致性。
- 地图服务和 AI 问答作为扩展能力接入，不影响核心租赁主链路。

### 建议配图

- 论文 `图4-1 系统总体架构图`

### 答辩追问时可展示代码

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/system/controller/AuthController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/SaTokenConfig.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/RabbitConfig.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`

### 可直接说的话

`系统整体采用前后端分离的 B/S 架构。H5 端主要服务租客和房东，Admin 端服务管理员，后端基于 SpringBoot 统一处理认证、业务和数据访问。在基础设施方面，我引入了 MySQL、Redis、RabbitMQ、XXL-JOB 和 MinIO，用于数据持久化、缓存、异步处理、补偿任务和文件管理。`

---

## 第4页 功能结构设计

### PPT标题建议

`功能结构设计`

### 页面内容

- 角色划分：
  - `租客`：找房、预约、签约、缴费、报修
  - `房东`：发布房源、确认预约、审批签约、查看账单、处理报修
  - `管理员`：审核房源、管理合同、账单、预约、报修、用户和日志
- 核心功能模块：
  - 用户与认证模块
  - 房源管理模块
  - 预约管理模块
  - 合同管理模块
  - 账单管理模块
  - 报修管理模块
  - 地图辅助与 AI 问答模块

### 讲解要点

- 功能模块是围绕租赁业务对象拆分的，不是随意分页。
- 房源是入口，预约是连接线上与线下的关键环节，合同和账单决定履约主流程，报修对应租后服务闭环。
- 管理员后台负责审核和治理，不直接替代前台业务。

### 建议配图

- 论文 `图4-2 系统功能模块图`
- 如果版面允许，可补一张三角色用例图摘要

### 答辩追问时可展示代码

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/controller/HouseController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/controller/LandlordHouseController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/admin/controller/AdminHouseController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/controller/AppointmentController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/controller/AgreementController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/controller/RentBillController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/repair/controller/RepairOrderController.java`

### 可直接说的话

`在功能设计上，我把系统划分为用户认证、房源、预约、合同、账单、报修等核心模块。这样的划分方式与租赁业务对象保持一致，便于后续控制状态流转，也便于不同角色在统一规则下协同工作。`

---

## 第5页 核心业务流程与详细设计

### PPT标题建议

`核心业务流程与详细设计`

### 页面内容

- 主流程可概括为：
  `房东发布房源 -> 管理员审核 -> 租客找房 -> 提交预约 -> 房东确认 -> 租客申请合同 -> 双方签署 -> 合同生效 -> 生成账单 -> 租后报修`
- 关键设计点：
  - 预约必须先确认，合同申请才能继续
  - 合同必须双边签署后才能生效
  - 合同生效后自动联动房源状态与账单生成
  - 报修建立在已签约场景之上，形成租后服务闭环

### 讲解要点

- 这是整场答辩最核心的一页。
- 要强调“状态流转”而不是“页面切换”。
- 业务主链路的关键价值在于：
  `把多角色协作过程收敛成系统可校验的状态推进过程。`

### 建议配图

- 论文 `图3-4 核心业务流程图`
- 论文 `图4-10 合同流转流程图`

### 答辩追问时可展示代码

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/service/impl/AppointmentServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/service/impl/AgreementServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/service/impl/RentBillServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/repair/service/impl/RepairOrderServiceImpl.java`

### 可直接说的话

`本系统的核心不是简单实现几个模块，而是把房东、租客和管理员的协作过程组织成一个可校验的业务主链路。例如，预约只有在房东确认后才能推进到合同申请，合同只有在双方签署后才能生效，合同生效后系统还会继续联动房源状态变化和账单生成。`

---

## 第6页 核心技术亮点

### PPT标题建议

`核心技术亮点`

### 页面内容

#### 亮点1：延迟消息 + 定时补偿，保障状态一致性

- 预约超时未确认自动取消
- 合同签署超时自动作废
- 账单到期自动标记逾期
- 使用 `RabbitMQ 延迟消息` + `XXL-JOB 兜底扫描`

#### 亮点2：Redis 提升访问效率并辅助状态管理

- 房源详情缓存
- 登录失败次数记录
- 地图结果缓存
- AI 会话上下文记忆

#### 亮点3：扩展能力接入真实业务场景

- `高德地图`：区域、位置、提示词辅助
- `Spring AI + SSE`：提供“问问管家”智能咨询入口

### 讲解要点

- 老师通常会问“你的系统亮点是什么”，这页就是标准答案。
- 不要把亮点讲成“用了很多框架”，而要讲“这些技术解决了什么问题”。
- 重点突出两个词：
  `状态一致性`
  `业务闭环`

### 建议配图

- 论文 `图4-11`、`图4-12`、`图4-13` 中任选一张超时处理时序图
- 论文 `图5-11 AI助手页`

### 答辩追问时可展示代码

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/publisher/AppointmentTimeoutProducer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/listener/AppointmentTimeoutConsumer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/task/AppointmentExpireScanTask.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/publisher/AgreementTimeoutProducer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/listener/AgreementTimeoutConsumer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/task/AgreementExpireScanTask.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/publisher/BillOverdueProducer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/listener/BillOverdueListener.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/task/BillOverdueScanTask.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`

### 可直接说的话

`我认为本系统最大的亮点在于，它不只是实现了业务功能，还考虑了关键状态的可靠推进。例如预约、合同和账单这几个容易卡住的环节，我采用了 RabbitMQ 延迟消息和 XXL-JOB 兜底补偿相结合的方式，保证系统在超时或异步异常场景下仍然能够回到正确状态。`

---

## 第7页 系统实现效果与测试验证

### PPT标题建议

`系统实现效果与测试验证`

### 页面内容

- 测试环境：
  - `SpringBoot + H5 + Admin 联调`
  - `MySQL / Redis / RabbitMQ / MinIO / XXL-JOB`
  - `docker-compose` 提供基础设施支撑
- 功能测试结果：
  - 用户认证与权限验证符合预期
  - 房源提交与审核符合预期
  - 预约时间冲突控制符合预期
  - 合同双边签署状态限制符合预期
  - 合同生效后账单生成符合预期
  - 账单支付与退款边界符合预期
- 关键流程验证：
  - 主业务闭环能够跑通
  - 超时与补偿机制有效
  - 并发重复操作受到约束

### 讲解要点

- 这页不要讲“我测了很多”，而要讲“我重点验证了什么规则”。
- 强调测试覆盖的是业务边界和状态边界，而不是只看接口是否返回成功。
- 如果老师问结果，可以直接回答：
  `论文中的主要测试场景均符合预期。`

### 建议配图

- 论文 `表6-1 租赁主链路功能测试用例`
- 论文 `表6-2 异常与补偿机制验证`
- 也可放 1~2 张系统实际运行截图

### 可直接说的话

`在测试部分，我重点验证的不是页面是否能打开，而是关键业务规则是否成立。例如预约冲突是否会被拦截、合同是否只能按正确顺序推进、账单是否会在合同生效后生成，以及超时场景下系统是否能够自动补偿。测试结果表明，系统主链路和关键异常场景都符合预期。`

---

## 第8页 总结与展望

### PPT标题建议

`总结与展望`

### 页面内容

#### 已完成内容

- 完成面向三类角色的房屋租赁系统设计与实现
- 实现房源、预约、合同、账单、报修等核心业务闭环
- 引入地图辅助和 AI 问答扩展能力
- 通过延迟消息与定时补偿提升状态管理可靠性

#### 当前不足

- 尚未接入真实第三方支付
- 仍以 `SpringBoot 单体架构` 为主
- 性能压测、监控告警和复杂网络稳定性还有待加强

#### 后续优化方向

- 接入真实支付与更完善的履约流程
- 增强监控、告警和压测能力
- 结合业务规模再考虑服务拆分与架构升级

### 讲解要点

- 总结要客观，不要只讲优点。
- 主动说出不足，通常会让答辩更稳。
- 最后一两句一定回到“本课题目标已经完成”。

### 可直接说的话

`总体来看，我已经完成了一套较完整的房屋租赁系统，实现了从房源、预约到合同、账单和报修的业务闭环，并对关键状态一致性问题做了可靠性设计。当然，系统目前还没有接入真实支付，性能与监控方面也还有提升空间，但它已经能够较稳定地支撑毕业设计所要求的功能演示和系统说明。`

---

## 系统演示顺序建议

### 演示目标

- 演示不要贪多，重点展示“主链路”与“亮点”
- 以 `1条完整业务链` 为核心，老师最容易看懂

### 推荐演示顺序

1. `登录与角色区分`
   - 展示租客、房东、管理员入口不同
   - 说明系统是多角色设计
2. `房东发布房源`
   - 展示发布页、草稿或图片上传
3. `管理员审核房源`
   - 展示审核通过后房源才能上架
4. `租客找房并提交预约`
   - 展示筛选、详情页、预约表单
5. `房东确认预约`
   - 说明预约状态从待确认到已确认
6. `租客发起合同，双方签署`
   - 展示签署页或合同详情页
7. `系统生成账单`
   - 展示账单列表与账单详情
8. `租后报修`
   - 展示工单提交或房东处理页面
9. `如果时间够，再演示 AI 助手`
   - 简单问一个和租房业务相关的问题即可

### 演示时要强调的话

- `房源未审核前，租客不可见`
- `预约确认后，合同流程才能继续`
- `合同生效后，系统会联动生成账单`
- `报修说明系统不只覆盖签约前，也覆盖签约后服务`
- `AI 功能是辅助能力，不替代核心业务`

---

## 答辩时建议重点熟悉的代码位置

### 认证与权限

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/system/controller/AuthController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/system/service/impl/AuthServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/config/SaTokenConfig.java`

### 房源

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/controller/HouseController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/controller/LandlordHouseController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/house/service/impl/HouseServiceImpl.java`

### 预约

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/controller/AppointmentController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/service/impl/AppointmentServiceImpl.java`

### 合同

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/controller/AgreementController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/service/impl/AgreementServiceImpl.java`

### 账单

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/controller/RentBillController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/service/impl/RentBillServiceImpl.java`

### 报修

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/repair/controller/RepairOrderController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/repair/service/impl/RepairOrderServiceImpl.java`

### 超时控制与补偿

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/publisher/AppointmentTimeoutProducer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/appointment/listener/AppointmentTimeoutConsumer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/task/AppointmentExpireScanTask.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/publisher/AgreementTimeoutProducer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/agreement/listener/AgreementTimeoutConsumer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/task/AgreementExpireScanTask.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/publisher/BillOverdueProducer.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/bill/listener/BillOverdueListener.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/common/task/BillOverdueScanTask.java`

### AI 辅助咨询

- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiChatController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/controller/AiSessionController.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiChatServiceImpl.java`
- `backend/src/main/java/com/snowvictor/renthousebackend/modules/ai/service/impl/AiSessionServiceImpl.java`

---

## 10分钟讲解时间分配建议

- 第1页：`30秒`
- 第2页：`50秒`
- 第3页：`1分钟`
- 第4页：`1分钟`
- 第5页：`1分30秒`
- 第6页：`1分30秒`
- 第7页：`1分钟`
- 第8页：`40秒`
- 系统演示：`3分钟左右`

---

## 最后建议

- PPT 不要堆太多字，每页保留 `3~5 个关键词 + 1 张图` 即可
- 真正讲的时候，重点放在 `业务闭环`、`状态流转`、`系统亮点`
- 如果老师让你展示代码，优先打开：
  - 认证登录
  - 预约/合同主流程
  - 延迟消息与补偿
  - AI 问答入口
- 如果时间紧，AI 模块可以作为加分项，不一定放进主演示链路
