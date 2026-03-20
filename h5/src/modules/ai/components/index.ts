/**
 * AI 对话模块 - 组件导出
 *
 * @module ai/components
 */

export { default as AiChatShell } from './AiChatShell.vue'
export { default as AiChatHeader } from './AiChatHeader.vue'
export { default as AiMessageList } from './AiMessageList.vue'
export { default as AiMessageItem } from './AiMessageItem.vue'
export { default as AiComposer } from './AiComposer.vue'
export { default as AiSessionDrawer } from './AiSessionDrawer.vue'
export { default as AiWelcomeScreen } from './AiWelcomeScreen.vue'
export { default as AiScrollToBottom } from './AiScrollToBottom.vue'

// 渲染器
export { default as MarkdownPart } from './renderers/MarkdownPart.vue'
export { default as HouseCardPart } from './renderers/HouseCardPart.vue'
export { default as ActionButtonsPart } from './renderers/ActionButtonsPart.vue'
export { default as CitationListPart } from './renderers/CitationListPart.vue'
export { default as UnknownPart } from './renderers/UnknownPart.vue'
