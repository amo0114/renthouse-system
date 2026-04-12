/**
 * AI 对话模块 - 滚动控制 Composable
 *
 * 提供平滑滚动、滚动到底部、滚动位置检测等功能
 *
 * @module ai/composables/useAiScroll
 */

import { ref, onMounted, onBeforeUnmount, type Ref } from 'vue'

/**
 * 滚动控制配置
 */
export interface UseAiScrollOptions {
  /** 是否自动滚动到底部，默认 true */
  autoScroll?: boolean
  /** 滚动到底部的阈值（距离底部多少像素认为接近底部），默认 80 */
  threshold?: number
  /** 平滑滚动动画时长（毫秒），默认 200 */
  scrollDuration?: number
}

/**
 * 滚动控制返回值
 */
export interface UseAiScrollReturn {
  /** 滚动容器引用 */
  scrollRef: Ref<HTMLElement | null>
  /** 是否接近底部 */
  isNearBottom: Ref<boolean>
  /** 是否显示回到底部按钮 */
  showScrollButton: Ref<boolean>
  /** 滚动到底部 */
  scrollToBottom: (force?: boolean) => void
  /** 滚动到指定元素 */
  scrollToElement: (element: HTMLElement, offset?: number) => void
  /** 处理滚动事件 */
  onScroll: () => void
  /** 强制更新滚动状态 */
  updateScrollState: () => void
}

/**
 * 滚动控制 Composable
 *
 * @param options - 配置选项
 * @returns 滚动控制接口
 */
export function useAiScroll(_options: UseAiScrollOptions = {}): UseAiScrollReturn {
  const {
    threshold = 80,
    scrollDuration = 200
  } = _options

  /** 滚动容器引用 */
  const scrollRef = ref<HTMLElement | null>(null)

  /** 是否接近底部 */
  const isNearBottom = ref(true)

  /** 是否显示回到底部按钮 */
  const showScrollButton = ref(false)

  /** requestAnimationFrame ID */
  let scrollRafId: number | null = null

  /** 是否正在平滑滚动 */
  let isSmoothScrolling = false

  /**
   * 滚动到底部
   *
   * @param force - 是否强制滚动（忽略 isNearBottom）
   */
  function scrollToBottom(force = false): void {
    if (!force && !isNearBottom.value) return

    // 使用 RAF 防止重复滚动
    if (scrollRafId) return

    scrollRafId = requestAnimationFrame(() => {
      scrollRafId = null
      if (scrollRef.value) {
        if (isSmoothScrolling) return

        // 检查是否需要平滑滚动
        const el = scrollRef.value
        const distanceToBottom = el.scrollHeight - el.scrollTop - el.clientHeight

        if (distanceToBottom > 500) {
          // 大距离直接跳转
          el.scrollTop = el.scrollHeight
        } else {
          // 小距离平滑滚动
          isSmoothScrolling = true
          el.scrollTo({
            top: el.scrollHeight,
            behavior: 'smooth'
          })
          setTimeout(() => {
            isSmoothScrolling = false
          }, scrollDuration)
        }

        isNearBottom.value = true
        showScrollButton.value = false
      }
    })
  }

  /**
   * 滚动到指定元素
   *
   * @param element - 目标元素
   * @param offset - 偏移量（像素）
   */
  function scrollToElement(element: HTMLElement, offset = 0): void {
    if (!scrollRef.value) return

    const container = scrollRef.value
    const containerRect = container.getBoundingClientRect()
    const elementRect = element.getBoundingClientRect()

    const scrollTop = container.scrollTop + (elementRect.top - containerRect.top) - offset

    container.scrollTo({
      top: scrollTop,
      behavior: 'smooth'
    })
  }

  /**
   * 处理滚动事件
   */
  function onScroll(): void {
    if (!scrollRef.value) return

    const el = scrollRef.value
    const distanceToBottom = el.scrollHeight - el.scrollTop - el.clientHeight

    isNearBottom.value = distanceToBottom < threshold
    showScrollButton.value = !isNearBottom.value
  }

  /**
   * 强制更新滚动状态
   */
  function updateScrollState(): void {
    onScroll()
  }

  // 生命周期
  onMounted(() => {
    if (scrollRef.value) {
      scrollRef.value.addEventListener('scroll', onScroll, { passive: true })
    }
  })

  onBeforeUnmount(() => {
    if (scrollRef.value) {
      scrollRef.value.removeEventListener('scroll', onScroll)
    }
    if (scrollRafId) {
      cancelAnimationFrame(scrollRafId)
      scrollRafId = null
    }
  })

  return {
    scrollRef,
    isNearBottom,
    showScrollButton,
    scrollToBottom,
    scrollToElement,
    onScroll,
    updateScrollState
  }
}
