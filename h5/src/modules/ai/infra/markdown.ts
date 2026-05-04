/**
 * AI 对话模块 - Markdown 渲染管线
 *
 * 提供批处理渲染、安全过滤、性能优化
 *
 * @module ai/infra/markdown
 */

import { marked } from 'marked'
import DOMPurify from 'dompurify'
import { shallowReactive } from 'vue'

// 配置 marked
marked.setOptions({
  breaks: true,
  gfm: true
})

const LARGE_TEXT_THRESHOLD = 2048

/** 流式期间不闭合的 ``` 围栏自动补齐，防止 marked 把后续文本当代码块渲染 */
export function balanceFences(md: string): string {
  const count = (md.match(/```/g) || []).length
  return count % 2 === 1 ? md + '\n```' : md
}

/**
 * DOMPurify 安全配置
 *
 * 收紧安全策略，防止 XSS 攻击
 */
const DOMPURIFY_CONFIG = {
  ALLOWED_TAGS: [
    'p', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
    'ul', 'ol', 'li', 'a', 'code', 'pre', 'blockquote',
    'table', 'thead', 'tbody', 'tr', 'th', 'td',
    'strong', 'em', 'del', 'hr', 'br', 'span'
    // 注意：移除了 img, div 以增强安全性
  ],
  ALLOWED_ATTR: ['href', 'target', 'rel'],
  FORBID_TAGS: ['script', 'style', 'iframe', 'img', 'video', 'object', 'embed'],
  FORBID_ATTR: ['onerror', 'onclick', 'onload', 'onmouseover', 'onfocus', 'onblur', 'style', 'class'],
  ALLOW_DATA_ATTR: false,
  ADD_ATTR: ['target']
}

/**
 * 安全地将 Markdown 转换为 HTML
 *
 * @param markdown - Markdown 文本
 * @returns 安全的 HTML 字符串
 */
export function renderMarkdown(md: string): string {
  if (!md) return ''
  if (md.length > LARGE_TEXT_THRESHOLD) return escapeHtml(md)   // 大文本降级
  try {
    const balanced = balanceFences(md)
    const raw = marked.parse(balanced)
    return DOMPurify.sanitize(typeof raw === 'string' ? raw : '', DOMPURIFY_CONFIG) as string
  } catch (e) {
    console.error('Markdown parse error:', e)
    return escapeHtml(md)
  }
}

/** 向后兼容 alias */
export const safeMarkdownToHtml = renderMarkdown

/**
 * HTML 转义（用于纯文本显示）
 *
 * @param text - 原始文本
 * @returns 转义后的文本
 */
export function escapeHtml(text: string): string {
  const map: Record<string, string> = {
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#039;'
  }
  return text.replace(/[&<>"']/g, (char) => map[char])
}

/**
 * Markdown 渲染管线配置
 */
export interface MarkdownPipelineConfig {
  /** 批处理延迟（毫秒），默认 120ms */
  batchDelay?: number
  /** 大文本阈值（字符数），默认 2048 */
  largeTextThreshold?: number
  /** 单个 part 渲染完成后的回调 */
  onRendered?: (partId: string, html: string) => void
}

/**
 * Markdown 渲染管线
 *
 * 用于流式渲染场景，提供批处理优化
 */
export interface MarkdownPipeline {
  /** 将 Part 加入渲染队列 */
  enqueue: (partId: string, rawText: string, final: boolean) => void
  /** 立即刷新队列中所有待渲染内容 */
  flush: () => void
  /** 获取渲染后的 HTML 缓存 */
  htmlCache: Map<string, string>
  /** 清除缓存 */
  clear: () => void
}

/**
 * 创建 Markdown 渲染管线
 *
 * @param config - 配置选项
 * @returns Markdown 管道实例
 */
export function createMarkdownPipeline(config: MarkdownPipelineConfig = {}): MarkdownPipeline {
  const { batchDelay = 120, largeTextThreshold = 2048, onRendered } = config

  /** 待渲染队列 */
  const queue = new Map<string, string>()

  /** HTML 缓存（响应式） */
  const htmlCache = shallowReactive(new Map<string, string>())

  /** 定时器 ID */
  let timer: ReturnType<typeof setTimeout> | null = null

  /**
   * 刷新队列，执行批量渲染
   */
  function flush(): void {
    for (const [partId, rawText] of queue) {
      const html = rawText.length > largeTextThreshold
        ? escapeHtml(rawText)
        : safeMarkdownToHtml(rawText)

      htmlCache.set(partId, html)
      onRendered?.(partId, html)
    }
    queue.clear()

    if (timer) {
      clearTimeout(timer)
      timer = null
    }
  }

  /**
   * 将 Part 加入渲染队列
   *
   * @param partId - Part ID
   * @param rawText - 原始 Markdown 文本
   * @param final - 是否为最终版本（立即渲染）
   */
  function enqueue(partId: string, rawText: string, final = false): void {
    queue.set(partId, rawText)

    if (final) {
      flush()
      return
    }

    // 延迟批处理
    if (timer) return
    timer = setTimeout(flush, batchDelay)
  }

  /**
   * 清除所有缓存
   */
  function clear(): void {
    queue.clear()
    htmlCache.clear()
    if (timer) {
      clearTimeout(timer)
      timer = null
    }
  }

  return {
    enqueue,
    flush,
    htmlCache,
    clear
  }
}

/**
 * 全局 Markdown 管道实例
 *
 * 用于跨组件共享渲染状态
 */
let globalPipeline: MarkdownPipeline | null = null

/**
 * 获取全局 Markdown 管道实例
 */
export function getMarkdownPipeline(): MarkdownPipeline {
  if (!globalPipeline) {
    globalPipeline = createMarkdownPipeline()
  }
  return globalPipeline
}

/**
 * 重置全局 Markdown 管道
 */
export function resetMarkdownPipeline(): void {
  if (globalPipeline) {
    globalPipeline.clear()
  }
  globalPipeline = null
}
