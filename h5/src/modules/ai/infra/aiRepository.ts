/**
 * AI 对话模块 - API Repository
 *
 * 封装 AI 相关 API 调用，提供类型安全的接口
 * 所有 API 调用统一收口到此处，便于维护和测试
 *
 * @module ai/infra/aiRepository
 */

import request from '@/utils/request'
import type { AiSession, SessionListResponse, HistoryMessageResponse } from '../domain/types'

// ==================== 会话管理 API ====================

/**
 * 创建 AI 会话
 */
export async function createAiSession(): Promise<{ data: { sessionId: string; title?: string; createdAt?: number } }> {
  return request({
    url: '/ai/session/create',
    method: 'post'
  })
}

/**
 * 获取 AI 会话列表
 * @alias listAiSessions - 兼容旧命名
 */
export async function fetchAiSessions(params: {
  page?: number
  size?: number
}): Promise<{ data: SessionListResponse }> {
  return request({
    url: '/ai/session/list',
    method: 'get',
    params
  })
}

/**
 * 获取 AI 会话列表（别名，兼容旧 API 命名）
 */
export const listAiSessions = fetchAiSessions

/**
 * 获取会话历史消息
 * @alias listAiSessionMessages - 兼容旧命名
 */
export async function fetchAiSessionMessages(params: {
  sessionId: string
  page?: number
  size?: number
  cursor?: string
}): Promise<{ data: HistoryMessageResponse }> {
  return request({
    url: '/ai/session/messages',
    method: 'get',
    params
  })
}

/**
 * 获取会话历史消息（别名，兼容旧 API 命名）
 */
export const listAiSessionMessages = fetchAiSessionMessages

/**
 * 更新会话标题
 */
export async function updateAiSessionTitle(data: {
  sessionId: string
  title: string
}): Promise<{ data: void }> {
  return request({
    url: '/ai/session/title',
    method: 'patch',
    data
  })
}

/**
 * 删除会话
 */
export async function deleteAiSession(sessionId: string): Promise<{ data: void }> {
  return request({
    url: `/ai/session/${sessionId}`,
    method: 'delete'
  })
}

// ==================== 对话 API ====================

/**
 * AI 同步对话（非流式）
 */
export async function aiChat(data: {
  question: string
  sessionId: string
}): Promise<{ data: string }> {
  return request({
    url: '/ai/chat',
    method: 'post',
    data
  })
}

// ==================== 类型导出 ====================

export type {
  AiSession,
  SessionListResponse,
  HistoryMessageResponse
}
