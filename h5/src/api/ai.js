import request from '@/utils/request'
import { getToken } from '@/utils/auth'

/**
 * AI 同步对话
 * @param {Object} data - { question, sessionId }
 * @returns {Promise} 返回 Result<String>
 */
export function aiChat(data) {
  return request({
    url: '/ai/chat',
    method: 'post',
    data
  })
}

/**
 * 创建 AI 会话
 */
export function createAiSession() {
  return request({
    url: '/ai/session/create',
    method: 'post'
  })
}

/**
 * AI 会话列表
 */
export function listAiSessions(params) {
  return request({
    url: '/ai/session/list',
    method: 'get',
    params
  })
}

/**
 * AI 会话消息列表
 */
export function listAiSessionMessages(params) {
  return request({
    url: '/ai/session/messages',
    method: 'get',
    params
  })
}

/**
 * 修改会话标题
 */
export function updateAiSessionTitle(data) {
  return request({
    url: '/ai/session/title',
    method: 'patch',
    data
  })
}

/**
 * 删除会话
 */
export function deleteAiSession(sessionId) {
  return request({
    url: `/ai/session/${sessionId}`,
    method: 'delete'
  })
}

/**
 * AI 流式对话（SSE）
 * 使用 fetch 原生 API 处理 Server-Sent Events 流
 *
 * @param {Object} data - { question, sessionId }
 * @param {Function} onChunk - 每收到一个 token 片段时的回调
 * @param {Function} onDone - 流结束时的回调
 * @param {Function} onError - 出错时的回调
 * @returns {AbortController} 可用于取消请求
 */
export function aiChatStream(data, { onChunk, onDone, onError }) {
  const controller = new AbortController()
  const baseURL = import.meta.env.VITE_APP_BASE_API
  const token = getToken()

  fetch(`${baseURL}/ai/stream`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify(data),
    signal: controller.signal
  })
    .then(async (response) => {
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
      }
      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      // SSE 行可能跨 chunk 拆分，用 buffer 拼接不完整的行
      let buffer = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) break

        buffer += decoder.decode(value, { stream: true })

        // 逐行解析：遇到换行符就处理一行
        let eolIndex
        while ((eolIndex = buffer.indexOf('\n')) >= 0) {
          const line = buffer.slice(0, eolIndex).trim()
          buffer = buffer.slice(eolIndex + 1)

          if (!line) continue // 空行（SSE 事件分隔符），跳过
          if (!line.startsWith('data:')) continue // 非 data 行，跳过

          const content = line.replace(/^data:\s?/, '')
          if (content === '[END]') {
            onDone?.()
            return
          }
          onChunk?.(content)
        }
      }
      // 处理 buffer 中残留的最后一行（流结束时可能没有尾部换行）
      const lastLine = buffer.trim()
      if (lastLine && lastLine.startsWith('data:')) {
        const content = lastLine.replace(/^data:\s?/, '')
        if (content === '[END]') {
          onDone?.()
          return
        }
        onChunk?.(content)
      }
      // 流正常结束但没收到 [END]
      onDone?.()
    })
    .catch((err) => {
      if (err.name !== 'AbortError') {
        onError?.(err)
      }
    })

  return controller
}

/**
 * AI 流式对话（v2 事件协议）
 * 每条 SSE data 为 JSON 事件：
 * { version,event,messageId,partId,partType,seq,payload,ts }
 */
export function aiChatStreamV2(data, { onEvent, onDone, onError }) {
  const controller = new AbortController()
  const baseURL = import.meta.env.VITE_APP_BASE_API
  const token = getToken()

  fetch(`${baseURL}/ai/stream/v2`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify(data),
    signal: controller.signal
  })
    .then(async (response) => {
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
      }

      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) break

        buffer += decoder.decode(value, { stream: true })
        let eolIndex
        while ((eolIndex = buffer.indexOf('\n')) >= 0) {
          const line = buffer.slice(0, eolIndex).trim()
          buffer = buffer.slice(eolIndex + 1)
          if (!line || !line.startsWith('data:')) continue

          const content = line.replace(/^data:\s?/, '')
          if (!content) continue
          let evt
          try {
            evt = JSON.parse(content)
          } catch (e) {
            console.warn('AI stream v2 parse failed:', content)
            continue
          }
          onEvent?.(evt)
          if (evt?.event === 'done') {
            onDone?.()
            return
          }
        }
      }

      const lastLine = buffer.trim()
      if (lastLine && lastLine.startsWith('data:')) {
        const content = lastLine.replace(/^data:\s?/, '')
        if (content) {
          try {
            const evt = JSON.parse(content)
            onEvent?.(evt)
            if (evt?.event === 'done') {
              onDone?.()
              return
            }
          } catch (e) {
            console.warn('AI stream v2 last-line parse failed:', content)
          }
        }
      }
      onDone?.()
    })
    .catch((err) => {
      if (err.name !== 'AbortError') {
        onError?.(err)
      }
    })

  return controller
}
