<script setup lang="ts">
/**
 * AI 对话模块 - 输入框组件
 */

import { ref } from 'vue'

const props = defineProps<{
  disabled?: boolean
  loading?: boolean
  placeholder?: string
  maxLength?: number
}>()

const emit = defineEmits<{
  send: [text: string]
}>()

const inputVal = ref('')
const textareaRef = ref<HTMLTextAreaElement | null>(null)
let isComposing = false
const maxLength = props.maxLength || 500
const placeholder = props.placeholder || '输入你的问题，回车发送'

function handleSend() {
  if (isComposing) return
  const text = inputVal.value.trim()
  if (!text || props.disabled || props.loading) return

  inputVal.value = ''
  resetTextareaHeight()
  emit('send', text)
}

function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}

function handleCompositionStart() { isComposing = true }
function handleCompositionEnd() { isComposing = false }

function autoResize() {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 120) + 'px'
}

function resetTextareaHeight() {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
}

function handleInput() { autoResize() }
function focus() { textareaRef.value?.focus() }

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
    <div class="composer-shell">
      <div class="composer-inner">
        <textarea
          ref="textareaRef"
          v-model="inputVal"
          class="composer-input"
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
          class="composer-send-btn"
          :disabled="!inputVal.trim() || disabled || loading"
          @click="handleSend"
        >
          <transition name="fade" mode="out-in">
            <van-icon v-if="loading" name="loading" class="spin-icon" />
            <span v-else class="send-text">发送</span>
          </transition>
        </button>
      </div>
    </div>
  </footer>
</template>

<style scoped lang="scss">
.ai-composer {
  padding: 12px 16px calc(16px + env(safe-area-inset-bottom));
  background: transparent;
  flex-shrink: 0;
  z-index: 30;
}

.composer-shell {
  background: var(--ai-surface);
  border: 1px solid var(--ai-border-subtle);
  border-radius: 16px;
  padding: 4px 6px 4px 16px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.04);
  transition: all 0.3s var(--ai-easing);

  &:focus-within {
    border-color: var(--ai-primary);
    box-shadow: 0 8px 24px rgba(31, 91, 73, 0.08);
  }
}

.composer-inner {
  display: flex;
  align-items: center;
  gap: 12px;
}

.composer-input {
  flex: 1;
  min-height: 24px;
  max-height: 120px;
  padding: 10px 0;
  font-size: 15px;
  border: none;
  outline: none;
  background: transparent;
  color: var(--ai-text-body);
  resize: none;
  overflow-y: auto;
  line-height: 1.4;

  &::placeholder {
    color: var(--ai-text-light);
    opacity: 0.8;
  }
}

.composer-send-btn {
  flex-shrink: 0;
  min-width: 48px;
  height: 32px;
  padding: 0 8px;
  border: none;
  border-radius: 10px;
  background: var(--ai-primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.2s;

  .send-text {
    font-size: 12px;
    font-weight: 600;
  }

  &:active:not(:disabled) {
    transform: scale(0.95);
    opacity: 0.8;
  }

  &:disabled {
    background: #f1f3f5;
    color: #adb5bd;
    cursor: not-allowed;
  }
}

.spin-icon {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

// Dark mode tweaks
.dark {
  .composer-shell {
    background: var(--ai-surface);
    border-color: var(--ai-border);
  }
  .composer-send-btn:disabled {
    background: #1e293b;
    color: #475569;
  }
}
</style>
