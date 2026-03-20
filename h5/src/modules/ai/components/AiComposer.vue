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
    <div class="composer-inner">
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
      <button
        type="button"
        class="send-btn"
        :disabled="!inputVal.trim() || disabled || loading"
        @click="handleSend"
      >
        <van-icon v-if="loading" name="loading" class="loading-icon" />
        <van-icon v-else name="guide-o" size="18" />
      </button>
    </div>
  </footer>
</template>

<style scoped lang="scss">
.ai-composer {
  padding: 10px 16px;
  background: var(--ai-surface);
  border-top: 1px solid var(--ai-border-light);
  padding-bottom: calc(10px + env(safe-area-inset-bottom));
  flex-shrink: 0;
}

.composer-inner {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  background: var(--ai-bg);
  border-radius: 24px;
  padding: 6px 6px 6px 16px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.04);
}

.chat-input {
  flex: 1;
  min-height: 32px;
  max-height: 100px;
  padding: 6px 0;
  font-size: 15px;
  border: none;
  outline: none;
  background: transparent;
  color: var(--ai-text);
  resize: none;
  overflow-y: auto;
  line-height: 1.5;
  font-family: inherit;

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
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  border-radius: 50%;
  background: linear-gradient(135deg, #16a085 0%, #1abc9c 100%);
  color: #fff;
  cursor: pointer;
  transition: all 0.2s ease;

  &:active:not(:disabled) {
    transform: scale(0.92);
  }

  &:disabled {
    background: var(--ai-border);
    color: var(--ai-text-tertiary);
    cursor: not-allowed;
  }

  .loading-icon {
    animation: spin 1s linear infinite;
  }
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

// 暗色模式
.dark {
  .composer-inner {
    background: var(--ai-surface-elevated);
  }
}
</style>
