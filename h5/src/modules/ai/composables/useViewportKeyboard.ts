/**
 * AI 对话模块 - 视口键盘适配 Composable
 *
 * 监听 visualViewport 变化，处理移动端键盘弹起时的布局适配
 *
 * @module ai/composables/useViewportKeyboard
 */

import { ref, computed, onMounted, onBeforeUnmount } from 'vue'

/**
 * 视口键盘适配返回值
 */
export interface UseViewportKeyboardReturn {
  /** 键盘高度（像素） */
  keyboardHeight: Ref<number>
  /** 键盘是否可见 */
  isKeyboardVisible: Ref<boolean>
  /** 视口高度 */
  viewportHeight: Ref<number>
  /** 视口宽度 */
  viewportWidth: Ref<number>
  /** 开始监听 */
  startListening: () => void
  /** 停止监听 */
  stopListening: () => void
}

/**
 * 视口键盘适配 Composable
 *
 * 使用 visualViewport API 精确检测键盘弹起
 *
 * @returns 视口键盘适配接口
 */
export function useViewportKeyboard(): UseViewportKeyboardReturn {
  /** 键盘高度 */
  const keyboardHeight = ref(0)

  /** 视口高度 */
  const viewportHeight = ref(window.innerHeight)

  /** 视口宽度 */
  const viewportWidth = ref(window.innerWidth)

  /** 是否正在监听 */
  let isListening = false

  /** 事件处理函数 */
  let handleResize: (() => void) | null = null

  /**
   * 键盘是否可见
   */
  const isKeyboardVisible = computed(() => keyboardHeight.value > 0)

  /**
   * 处理视口大小变化
   */
  function handleViewportChange(): void {
    if (!window.visualViewport) return

    const vv = window.visualViewport
    viewportHeight.value = vv.height
    viewportWidth.value = vv.width

    // 计算键盘高度
    const heightDiff = window.innerHeight - vv.height
    keyboardHeight.value = Math.max(0, heightDiff)

    // 设置 CSS 变量供样式使用
    const panel = document.querySelector('.ai-chat-panel') as HTMLElement | null
    if (panel) {
      panel.style.setProperty('--keyboard-offset', `${keyboardHeight.value}px`)
    }
  }

  /**
   * 开始监听视口变化
   */
  function startListening(): void {
    if (isListening || !window.visualViewport) return

    handleResize = handleViewportChange
    window.visualViewport.addEventListener('resize', handleResize)
    window.visualViewport.addEventListener('scroll', handleResize)
    handleViewportChange() // 初始化
    isListening = true
  }

  /**
   * 停止监听视口变化
   */
  function stopListening(): void {
    if (!isListening || !window.visualViewport || !handleResize) return

    window.visualViewport.removeEventListener('resize', handleResize)
    window.visualViewport.removeEventListener('scroll', handleResize)
    isListening = false

    // 重置 CSS 变量
    const panel = document.querySelector('.ai-chat-panel') as HTMLElement | null
    if (panel) {
      panel.style.setProperty('--keyboard-offset', '0px')
    }
  }

  // 生命周期
  onMounted(() => {
    startListening()
  })

  onBeforeUnmount(() => {
    stopListening()
  })

  return {
    keyboardHeight,
    isKeyboardVisible,
    viewportHeight,
    viewportWidth,
    startListening,
    stopListening
  }
}

/**
 * 检测 visualViewport API 是否可用
 */
export function isVisualViewportSupported(): boolean {
  return typeof window !== 'undefined' && !!window.visualViewport
}

/**
 * 检测 dvh 单位是否支持
 */
export function isDvhSupported(): boolean {
  if (typeof CSS === 'undefined' || typeof CSS.supports !== 'function') {
    return false
  }
  return CSS.supports('height', '1dvh')
}
