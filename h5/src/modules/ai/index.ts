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

// Domain
export * from './domain'

// Infrastructure
export * from './infra'

// Composables
export * from './composables'

// Store
export { useAiChatStore } from './stores/useAiChatStore'
export type { AiChatStore } from './stores/useAiChatStore'

// Components
export * from './components'
