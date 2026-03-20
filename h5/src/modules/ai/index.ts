/**
 * AI 对话模块
 *
 * 企业级重构版本，提供：
 * - 类型安全的领域层
 * - Pinia 状态管理
 * - 可复用的 composables
 * - 组件化 UI
 *
 * @module ai
 */

// Domain - 类型定义
export type {
  StreamPhase,
  AiSession,
  AiMessage,
  AiMessageWithParts,
  AiPartType,
  AiPart,
  MarkdownTextPart,
  HouseCardPart,
  ActionButtonsPart,
  CitationListPart,
  ErrorNoticePart,
  AiStreamEvent,
  StreamState,
  HistoryState,
  SessionListResponse,
  HistoryMessageResponse
} from './domain/types'

// Domain - 工具函数
export {
  generateId,
  createEmptyAiMessage,
  createEmptyPart,
  mergePartData
} from './domain/applyStreamEvent'

// Infrastructure
export {
  createSseClient,
  type SseClient,
  type SseClientOptions
} from './infra/sseClient'

export {
  safeMarkdownToHtml,
  escapeHtml,
  createMarkdownPipeline,
  type MarkdownPipeline
} from './infra/markdown'

export {
  createAiSession,
  fetchAiSessions,
  listAiSessions,
  fetchAiSessionMessages,
  listAiSessionMessages,
  updateAiSessionTitle,
  deleteAiSession,
  aiChat
} from './infra/aiRepository'

// Composables
export {
  useAiScroll,
  type UseAiScrollOptions,
  type UseAiScrollReturn
} from './composables/useAiScroll'

export {
  useViewportKeyboard,
  type UseViewportKeyboardReturn,
  isVisualViewportSupported,
  isDvhSupported
} from './composables/useViewportKeyboard'

// Store
export { useAiChatStore } from './stores/useAiChatStore'
export type { AiChatStore } from './stores/useAiChatStore'

// Components - 重命名避免与类型冲突
export {
  AiChatShell,
  AiChatHeader,
  AiMessageList,
  AiMessageItem,
  AiComposer,
  AiSessionDrawer,
  AiWelcomeScreen,
  AiScrollToBottom,
  // 渲染器组件
  MarkdownPart as MarkdownPartComponent,
  HouseCardPart as HouseCardPartComponent,
  ActionButtonsPart as ActionButtonsPartComponent,
  CitationListPart as CitationListPartComponent,
  UnknownPart
} from './components'
