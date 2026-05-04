# Phase 3b 切分决策

| 字段 | 值 |
|---|---|
| 日期 | 2026-05-04 |
| 状态 | Approved（用户拍板 + brainstorming 锁定） |
| 范围 | Phase 3b 实施切分，**不修改** plan §Phase 3b 的任务内容 |
| 关联文档 | `docs/superpowers/plans/2026-05-03-ai-chat-sse-refactor-plan.md` §Phase 3b（line 2537+） |
| 关联 commit | 上游 Phase 3a `6cdc573 refactor(ai-h5): domain + store rebuilt around segments timeline` |

---

## 1. 背景

Phase 3a 已 commit。前端 domain + store + utility 全部切到 segments 模型，留下 28 个 tsc 错误，全部在 Phase 3b/3c 边界。Phase 3b 涉及 7 文件修改 + 1 新建 + 3 删除，是本次重构最大的改动密集区。

候选切分方案：

1. **一把梭跑完整 7+1 文件**：最快，但 AiMessageItem.vue 大改吞掉大部分 review 信号，类型/渲染回归在多文件之间难定位。
2. **暂停复盘 3a**：3a 真状态源已稳定，留下的 28 个错全是消费端没跟上，方向稳。继续即可。
3. **按依赖拆 2 pass，最终单 commit**：Pass A 改渲染器入参契约（纯增量），Pass B 改消费侧并完成清理。

锁定 Option 3。

## 2. 强约束（决定切分形状）

执行前的代码探查发现两条硬约束，约束 Pass A 的边界：

### 2.1 AiMessageItem.vue 当前仍 import 3 个废弃 renderer

```
AiMessageItem.vue:11-13:
  import ActionButtonsPart from './renderers/ActionButtonsPart.vue'
  import CitationListPart from './renderers/CitationListPart.vue'
  import UnknownPart from './renderers/UnknownPart.vue'
AiMessageItem.vue:33-39: partRenderers map 用了它们
```

后果：若 Pass A 物理删除这 3 个文件，AiMessageItem.vue 立刻 "Cannot resolve module"，Pass A 中间态的 baseline 严重恶化，干扰 review 信号。**结论：删除时序必须延后到 Pass B 末尾**（在 AiMessageItem.vue rewrite 已先去掉 imports 之后）。

### 2.2 AiChatShell.vue:223/248 的 prop 类型不匹配

`store.streamState.messageId` 与 `store.activeSessionId` 类型为 `string | null`，但 `AiMessageList.streamingMessageId` 与 `AiSessionDrawer.activeSessionId` prop 当前声明为 `string | undefined`，造成 2 个 tsc 错。**结论：在 Pass B 顺手把 AiMessageList prop 类型改 `string | null`**（AiSessionDrawer 不在 Phase 3b 任务列表，但同处理避免遗留）。

## 3. 切分定义

### 3.1 Pass A · 渲染器入参契约升级（纯增量，3 文件）

| 操作 | 文件 | 对应 plan task |
|---|---|---|
| Modify | `h5/src/modules/ai/components/renderers/MarkdownPart.vue` | 3b.1 |
| Modify | `h5/src/modules/ai/components/renderers/HouseCardPart.vue` | 3b.2 |
| Create | `h5/src/modules/ai/components/renderers/ErrorSegment.vue` | 3b.3 |

**Pass A 后预期 tsc 状态**：~28（与 Pass A 前接近；2 错从 "import 缺失类型" 转移到 "AiMessageItem 还在 `<MarkdownPart :part="...">` 用旧 prop 名"），但**性质转移**：Pass A 完成后，剩余错误全部由消费侧引起，Pass B 范围更聚焦。

**Pass A 在隔离状态不可独立 commit。**

### 3.2 Pass B · 消费侧重写 + 清理（4 改 + 3 删）

| 操作 | 文件 | 对应 plan task |
|---|---|---|
| Modify | `h5/src/modules/ai/components/AiMessageItem.vue` | 3b.5（最大改动）|
| Modify | `h5/src/modules/ai/components/AiMessageList.vue` | 3b.4 + line 195/196 自身错 + AiMessageList prop 类型 `string \| null` |
| Modify | `h5/src/modules/ai/components/AiChatShell.vue` | 3b.6 + 顺手修 line 223/248 |
| Delete | `h5/src/modules/ai/components/renderers/UnknownPart.vue` | 3b.7 |
| Delete | `h5/src/modules/ai/components/renderers/ActionButtonsPart.vue` | 3b.7 |
| Delete | `h5/src/modules/ai/components/renderers/CitationListPart.vue` | 3b.7 |

**Pass B 后预期 tsc**：≤ 10，全部在 `modules/ai/index.ts`（Phase 3c 处理）。

## 4. 流水线节奏

```
1. Pass A implementer subagent
   ↓
2. 控制方人工 mid-check
   - git status: 3 文件 modified, 1 文件新建, 0 删除
   - tsc count + 分布
   - grep 验证未碰 Pass B 文件
   ↓
3. Pass B implementer subagent
   ↓
4. 控制方人工 verify
   - git status: 4 文件 modified, 1 文件新建, 3 删除
   - tsc ≤ 10 且全在 modules/ai/index.ts
   ↓
5. 并行 dispatch:
   - spec compliance reviewer (覆盖 Pass A + B 全量改动)
   - code quality reviewer
   ↓
6. 修 Important（如有），控制方手动 edit，不开新 subagent
   ↓
7. 用户授权 → 单 commit (plan §3107 commit message 模板)
```

## 5. 边界守则（写入每个 implementer prompt）

- ❌ Pass A 不删任何文件
- ❌ Pass A 不动 AiMessageItem.vue / AiMessageList.vue / AiChatShell.vue
- ❌ Pass B 不动 Phase 3c 出口文件（`components/index.ts`、`modules/ai/index.ts`）
- ❌ 双 pass 都不 commit、不 `git add`、不创建 `.bak`
- ✅ Pass A 中间态允许 tsc 数小幅波动（不要试图修 AiMessageItem 的 prop 不匹配——那是 Pass B 的事）
- ✅ Pass B 最终 tsc 必须 ≤ 10 且全在 `modules/ai/index.ts`
- ✅ Pass B 末尾的 `rm` 必须在 AiMessageItem.vue rewrite 已通过自检（imports 已去掉）之后

## 6. Reviewer 策略

**Pass-end 而非 mid-pass：**

- 跨 Pass A/B 的差异一起审，与最终 commit 视角一致
- Pass A 完成后**不**单独跑 reviewer subagent，由控制方人工 mid-check（grep + tsc 数 + 文件边界）
- 节省 2 次 reviewer call
- Pass A 完成时若发现严重偏离（碰了 Pass B 文件 / 改坏 markdown），立即停掉、不进 Pass B

**Pass B 末尾正式 review：**

- spec compliance + code quality 同时跑（与 Phase 3a 流程一致）
- spec 关注：P19（actions 提到 message 级）+ P22（AiMessageList 类型修复）+ 没碰 Phase 3c 出口
- code quality 关注：AiMessageItem.vue 重写质量、groupedSegments 算法、style 块复用、删除文件的 inbound 引用清理彻底

## 7. 回滚

每个 pass 在未 commit 前都可 `git checkout -- <files>` 回滚。最终 commit 后可 `git revert HEAD`。Phase 3a commit `6cdc573` 不动。
