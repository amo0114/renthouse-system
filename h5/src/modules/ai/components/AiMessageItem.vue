<script setup lang="ts">
/**
 * AI 对话模块 - 单条消息组件
 */

import { computed, type PropType } from 'vue'
import type { AiMessageWithParts, AiPart } from '../domain/types'
import MarkdownPart from './renderers/MarkdownPart.vue'
import HouseCardPart from './renderers/HouseCardPart.vue'
import ActionButtonsPart from './renderers/ActionButtonsPart.vue'
import CitationListPart from './renderers/CitationListPart.vue'
import UnknownPart from './renderers/UnknownPart.vue'

const props = defineProps({
  message: {
    type: Object as PropType<AiMessageWithParts>,
    required: true
  },
  isStreaming: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits<{
  regenerate: [messageId: string]
}>()

// Part 渲染器映射
const partRenderers: Record<string, any> = {
  markdown_text: MarkdownPart,
  house_card: HouseCardPart,
  action_buttons: ActionButtonsPart,
  citation_list: CitationListPart,
  error_notice: UnknownPart
}

// 解析 Part 渲染器
function resolvePartRenderer(type: string) {
  return partRenderers[type] || UnknownPart
}

// 是否显示操作按钮
const showActions = computed(() => {
  return !props.isStreaming && props.message.status === 'done' && props.message.role === 'ai'
})

// 复制消息
async function copyMessage() {
  const text = props.message.parts
    ?.map(p => p.type === 'markdown_text' ? (p as any).rawText : '')
    .filter(Boolean)
    .join('\n') || ''

  if (!text) return

  try {
    await navigator.clipboard.writeText(text)
    // TODO: show toast
  } catch {
    // Fallback
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.cssText = 'position:fixed;opacity:0'
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
    // TODO: show toast
  }
}

// 重新生成
function handleRegenerate() {
  emit('regenerate', props.message.id)
}
</script>

<template>
  <div :class="['msg-item', message.role]">
    <!-- AI 头像 - 品牌图标 -->
    <div v-if="message.role === 'ai'" class="msg-avatar ai-avatar">
      <svg viewBox="0 0 32 32" class="avatar-svg">
        <!-- 圆形背景 -->
        <circle cx="16" cy="16" r="15" fill="#e8f5e9"/>
        <!-- 小房子图标 -->
        <path d="M10 16 L16 11 L22 16" stroke="#16a085" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" fill="none"/>
        <rect x="12" y="16" width="8" height="6" rx="0.5" fill="#16a085"/>
        <rect x="15" y="18" width="2" height="4" rx="0.25" fill="#fff"/>
      </svg>
    </div>

    <!-- 消息气泡 -->
    <div :class="['msg-bubble', message.role]">
      <!-- AI 消息 -->
      <template v-if="message.role === 'ai'">
        <!-- Parts 渲染 -->
        <component
          v-for="part in message.parts"
          :key="part.id"
          :is="resolvePartRenderer(part.type)"
          :part="part"
        />

        <!-- 流式光标 -->
        <span v-if="isStreaming" class="ai-typing-cursor">▎</span>

        <!-- 操作按钮 -->
        <div v-if="showActions" class="msg-actions">
          <button type="button" class="msg-action-btn" @click="copyMessage">
            <van-icon name="description" size="14" />
            <span>复制</span>
          </button>
          <button type="button" class="msg-action-btn" @click="handleRegenerate">
            <van-icon name="replay" size="14" />
            <span>重新生成</span>
          </button>
        </div>
      </template>

      <!-- 用户消息 -->
      <template v-else>
        {{ message.content }}
      </template>
    </div>

    <!-- 用户头像 -->
    <div v-if="message.role === 'user'" class="msg-avatar user-avatar">
      <svg viewBox="0 0 32 32" class="avatar-svg">
        <circle cx="16" cy="16" r="15" fill="#e3f2fd"/>
        <circle cx="16" cy="13" r="5" fill="#1976d2"/>
        <path d="M7 27c0-5 4-9 9-9s9 4 9 9" fill="#1976d2"/>
      </svg>
    </div>
  </div>
</template>

<style scoped lang="scss">
.msg-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 16px;
  gap: 10px;

  &.ai {
    flex-direction: row;
  }

  &.user {
    flex-direction: row-reverse;
  }
}

.msg-avatar {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  overflow: hidden;

  &.ai-avatar {
    background: var(--ai-primary-light);
  }

  &.user-avatar {
    background: #e3f2fd;
  }
}

.avatar-svg {
  width: 100%;
  height: 100%;
}

.msg-bubble {
  max-width: 80%;
  padding: 12px 16px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;

  &.ai {
    background: var(--ai-surface);
    color: var(--ai-text);
    border-top-left-radius: 4px;
    box-shadow: 0 1px 3px var(--ai-shadow);
  }

  &.user {
    background: var(--ai-user-bubble);
    color: #fff;
    border-top-right-radius: 4px;
    white-space: pre-wrap;
  }
}

// 打字光标
.ai-typing-cursor {
  display: inline-block;
  color: var(--ai-primary);
  font-weight: 300;
  animation: cursor-blink 0.8s infinite;
  margin-left: 1px;
  vertical-align: baseline;
}

@keyframes cursor-blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

// 操作按钮
.msg-actions {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid var(--ai-border-light);
}

.msg-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: none;
  background: transparent;
  color: var(--ai-text-tertiary);
  font-size: 12px;
  padding: 4px 8px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.2s ease;

  &:active {
    background: var(--ai-primary-light);
    color: var(--ai-primary);
  }
}
</style>
