<script setup lang="ts">
/**
 * AI 对话模块 - 输入框组件
 */

import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'

const props = defineProps<{
  disabled?: boolean
  loading?: boolean
  placeholder?: string
  maxLength?: number
}>()

const emit = defineEmits<{
  send: [text: string]
}>()

// 输入值
const inputVal = ref('')

// 输入框引用
const textareaRef = ref<HTMLTextAreaElement | null>(null)

// 是否正在输入法组合
let isComposing = false

// 最大长度
const maxLength = props.maxLength || 500

// 占位符
const placeholder = props.placeholder || '描述你的租房需求...'

// 发送消息
function handleSend() {
  if (isComposing) return
  const text = inputVal.value.trim()
  if (!text || props.disabled || props.loading) return

  inputVal.value = ''
  resetTextareaHeight()

  emit('send', text)
}

// 处理键盘事件
function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}

// 输入法组合开始
function handleCompositionStart() {
  isComposing = true
}

// 输入法组合结束
function handleCompositionEnd() {
  isComposing = false
}

// 自动调整高度
function autoResize() {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 100) + 'px'
}

// 重置高度
function resetTextareaHeight() {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
}

// 输入事件
function handleInput() {
  autoResize()
}

// 聚焦输入框
function focus() {
  textareaRef.value?.focus()
}

// 暴露方法
defineExpose({
  focus,
  clear: () => {
    inputVal.value = ''
    resetTextareaHeight()
  }
})
</script>

<template>
  <footer class="ai-composer">
    <textarea
      ref="textareaRef"
      v-model="inputVal"
      class="chat-input"
      :placeholder="placeholder"
      :maxlength="maxLength"
      :disabled="disabled || loading"
      rows="1"
      @keydown="handleKeydown"
      @input="handleInput"
      @compositionstart="handleCompositionStart"
      @compositionend="handleCompositionEnd"
    ></textarea>
    <van-button
      type="primary"
      size="small"
      class="send-btn"
      :disabled="!inputVal.trim() || disabled || loading"
      @click="handleSend"
    >
      发送
    </van-button>
  </footer>
</template>

<style scoped lang="scss">
.ai-composer {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  background: var(--ai-surface);
  border-top: 1px solid var(--ai-border);
  padding-bottom: calc(10px + env(safe-area-inset-bottom));
  flex-shrink: 0;
}

.chat-input {
  flex: 1;
  min-height: 36px;
  max-height: 100px;
  padding: 8px 12px;
  font-size: 14px;
  border: 1px solid var(--ai-border);
  border-radius: 18px;
  outline: none;
  background: var(--ai-bg);
  color: var(--ai-text);
  transition: border-color var(--ai-transition-fast);
  resize: none;
  overflow-y: auto;
  line-height: 1.4;
  font-family: inherit;

  &:focus {
    border-color: var(--ai-primary);
  }

  &::placeholder {
    color: var(--ai-text-tertiary);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.send-btn {
  flex-shrink: 0;
  border-radius: 18px;
  padding: 0 16px;
  height: 36px;
  background: var(--ai-user-bubble);
  border-color: var(--ai-primary);
  align-self: flex-end;

  &:disabled,
  &[disabled] {
    background: var(--ai-border) !important;
    border-color: var(--ai-border) !important;
    color: var(--ai-text-tertiary) !important;
  }
}
</style>
