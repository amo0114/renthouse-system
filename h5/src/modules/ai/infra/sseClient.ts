/**
 * AI 对话模块 - SSE 客户端封装
 *
 * 提供版本控制、取消机制、错误处理
 *
 * @module ai/infra/sseClient
 */

import { getToken } from '@/utils/auth'
import type { AiStreamEvent } from '../domain/types'

/**
 * SSE 客户端配置
 */
export interface SseClientOptions {
  /** 事件回调 - 接收版本号用于防止旧响应回写 */
  onEvent: (event: AiStreamEvent, version: number) => void
  /** 完成回调 - 接收版本号 */
  onDone: (version: number) => void
  /** 错误回调 - 接收版本号 */
  onError: (error: Error, version: number) => void
  /** 超时时间（毫秒），默认 120000 (2分钟) */
  timeout?: number
  /** 基础 URL，默认使用环境变量 */
  baseURL?: string
}

/**
 * SSE 客户端实例
 */
export interface SseClient {
  /** 发起连接 */
  connect: (path: string, body: Record<string, unknown>, options: SseClientOptions) => AbortController
  /** 取消当前连接 */
  abort: () => void
  /** 检查版本是否为当前（用于防止旧响应回写） */
  isCurrent: (version: number) => boolean
  /** 获取当前版本号 */
  getVersion: () => number
  /** 是否正在连接 */
  isConnected: () => boolean
}

/**
 * 创建 SSE 客户端实例
 */
export function createSseClient(): SseClient {
  let currentController: AbortController | null = null
  let currentVersion = 0
  let isConnected = false

  return {
    connect(
      path: string,
      body: Record<string, unknown>,
      options: SseClientOptions
    ): AbortController {
      const { onEvent, onDone, onError, timeout = 120000 } = options

      // 递增版本号
      currentVersion++
      const version = currentVersion

      // 取消之前的连接
      if (currentController) {
        currentController.abort()
      }

      currentController = new AbortController()
      isConnected = true

      const baseURL = options.baseURL || import.meta.env.VITE_APP_BASE_API
      const token = getToken()
      const url = path.startsWith('http') ? path : `${baseURL}${path}`

      // 设置超时
      const timeoutId = setTimeout(() => {
        if (currentController && !currentController.signal.aborted) {
          currentController.abort()
          const error = new Error('请求超时')
          error.name = 'TimeoutError'
          onError(error, version)
          isConnected = false
        }
      }, timeout)

      fetch(url, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'text/event-stream',
          ...(token ? { Authorization: `Bearer ${token}` } : {})
        },
        body: JSON.stringify(body),
        signal: currentController.signal
      })
        .then(async (response) => {
          clearTimeout(timeoutId)

          if (!response.ok) {
            let errorMsg = `HTTP ${response.status}`
            try {
              const body = await response.json()
              if (body?.message) errorMsg = body.message
            } catch { /* 非 JSON，用默认 errorMsg */ }
            const error = new Error(errorMsg)
            error.name = response.status === 401 ? 'UnauthorizedError' : 'HttpError'
            throw error
          }

          if (!response.body) {
            throw new Error('Response body is null')
          }

          const reader = response.body.getReader()
          const decoder = new TextDecoder()
          let buffer = ''
          const TERMINAL_TYPES = new Set(['done', 'error'])
          let terminalSeen = false

          while (true) {
            const { done, value } = await reader.read()

            if (done) {
              // 处理 buffer 中残留的最后一行
              const lastLine = buffer.trim()
              if (lastLine && lastLine.startsWith('data:')) {
                const content = lastLine.replace(/^data:\s?/, '')
                if (content) {
                  try {
                    const evt = JSON.parse(content) as AiStreamEvent
                    onEvent(evt, version)
                    if (TERMINAL_TYPES.has(evt.type)) {
                      terminalSeen = true
                      isConnected = false
                      onDone(version)
                      return
                    }
                  } catch (e) {
                    console.warn('SSE last-line parse failed:', content)
                  }
                }
              }
              if (!terminalSeen) {
                isConnected = false
                onDone(version)
              }
              return
            }

            buffer += decoder.decode(value, { stream: true })

            // 逐行解析
            let eolIndex: number
            while ((eolIndex = buffer.indexOf('\n')) >= 0) {
              const line = buffer.slice(0, eolIndex).trim()
              buffer = buffer.slice(eolIndex + 1)

              if (!line || !line.startsWith('data:')) continue

              const content = line.replace(/^data:\s?/, '')
              if (!content) continue

              let evt: AiStreamEvent
              try {
                evt = JSON.parse(content) as AiStreamEvent
              } catch (e) {
                console.warn('SSE parse failed:', content)
                continue
              }

              onEvent(evt, version)

              if (TERMINAL_TYPES.has(evt.type)) {
                terminalSeen = true
                isConnected = false
                onDone(version)
                return
              }
            }
          }
        })
        .catch((error) => {
          clearTimeout(timeoutId)
          isConnected = false

          if (error.name === 'AbortError') {
            // 用户主动取消，不触发错误回调
            return
          }

          console.error('SSE error:', error)
          onError(error, version)
        })

      return currentController
    },

    abort() {
      if (currentController) {
        currentController.abort()
        currentController = null
        isConnected = false
      }
    },

    isCurrent(version: number): boolean {
      return version === currentVersion
    },

    getVersion(): number {
      return currentVersion
    },

    isConnected(): boolean {
      return isConnected
    }
  }
}

/**
 * 创建 SSE 连接（简化版，直接调用）
 */
export function createSseConnection(
  path: string,
  body: Record<string, unknown>,
  options: SseClientOptions
): AbortController {
  const client = createSseClient()
  return client.connect(path, body, options)
}
