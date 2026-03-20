<script setup lang="ts">
/**
 * AI 对话模块 - 会话列表组件
 *
 * 底部弹出 ActionSheet 风格，更符合移动端操作习惯
 */

import { ref, computed, type PropType } from 'vue'
import { showToast, showConfirmDialog } from 'vant'
import type { AiSession } from '../domain/types'

const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  sessions: {
    type: Array as PropType<AiSession[]>,
    default: () => []
  },
  activeSessionId: {
    type: String,
    default: null
  },
  order: {
    type: Array as PropType<string[]>,
    default: () => []
  }
})

const emit = defineEmits<{
  'update:visible': [value: boolean]
  switch: [sessionId: string]
  create: []
  rename: [sessionId: string, title: string]
  delete: [sessionId: string]
}>()

// 重命名弹窗
const renameDialogVisible = ref(false)
const renameInput = ref('')
let renamingSession: AiSession | null = null

// 按 order 排序的会话列表
const sortedSessions = computed(() => {
  const orderMap = new Map(props.order.map((id, index) => [id, index]))
  return [...props.sessions].sort((a, b) => {
    const orderA = orderMap.get(a.sessionId) ?? Infinity
    const orderB = orderMap.get(b.sessionId) ?? Infinity
    return orderA - orderB
  })
})

// 分组：今天、昨天、更早
const groupedSessions = computed(() => {
  const today: AiSession[] = []
  const yesterday: AiSession[] = []
  const earlier: AiSession[] = []
  const now = new Date()
  const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const yesterdayStart = todayStart - 24 * 60 * 60 * 1000

  for (const session of sortedSessions.value) {
    // 处理无效时间戳
    const ts = session.lastActiveAt
    if (!ts || typeof ts !== 'number' || isNaN(ts) || ts <= 0) {
      earlier.push(session)
      continue
    }
    if (ts >= todayStart) {
      today.push(session)
    } else if (ts >= yesterdayStart) {
      yesterday.push(session)
    } else {
      earlier.push(session)
    }
  }

  return [
    { label: '今天', sessions: today },
    { label: '昨天', sessions: yesterday },
    { label: '更早', sessions: earlier }
  ].filter(g => g.sessions.length > 0)
})

// 关闭
function handleClose() {
  emit('update:visible', false)
}

// 切换会话
function handleSwitch(session: AiSession) {
  if (session.sessionId === props.activeSessionId) {
    handleClose()
    return
  }
  emit('switch', session.sessionId)
  handleClose()
}

// 新建会话
function handleCreate() {
  emit('create')
  handleClose()
}

// 重命名会话
function handleRename(session: AiSession, e: Event) {
  e.stopPropagation()
  renamingSession = session
  renameInput.value = session.title || ''
  renameDialogVisible.value = true
}

// 确认重命名
async function confirmRename(action: string): Promise<boolean> {
  if (action !== 'confirm') return true

  const title = renameInput.value.trim()
  if (!title) {
    showToast('标题不能为空')
    return false
  }

  if (!renamingSession) return true

  emit('rename', renamingSession.sessionId, title)
  renamingSession = null
  return true
}

// 删除会话
async function handleDelete(session: AiSession, e: Event) {
  e.stopPropagation()
  try {
    await showConfirmDialog({
      title: '删除会话',
      message: '确认删除该会话？',
      confirmButtonColor: '#ee0a24'
    })
    emit('delete', session.sessionId)
  } catch {
    // 用户取消
  }
}

// 格式化时间
function formatTime(ts: number): string {
  // 处理无效时间戳
  if (!ts || typeof ts !== 'number' || isNaN(ts) || ts <= 0) {
    return ''
  }
  const d = new Date(ts)
  // 检查日期是否有效
  if (isNaN(d.getTime())) {
    return ''
  }
  const now = new Date()
  const hh = String(d.getHours()).padStart(2, '0')
  const mm = String(d.getMinutes()).padStart(2, '0')

  if (d.toDateString() === now.toDateString()) {
    return hh + ':' + mm
  }

  const month = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${month}-${day} ${hh}:${mm}`
}
</script>

<template>
  <!-- 遮罩层 -->
  <Transition name="fade">
    <div v-if="visible" class="session-overlay" @click="handleClose"></div>
  </Transition>

  <!-- 底部弹出面板 -->
  <Transition name="slide-up">
    <div v-if="visible" class="session-sheet">
      <!-- 头部 -->
      <div class="sheet-header">
        <h3 class="sheet-title">历史对话</h3>
        <button type="button" class="close-btn" @click="handleClose">
          <van-icon name="cross" size="20" />
        </button>
      </div>

      <!-- 新建按钮 -->
      <div class="sheet-actions">
        <button type="button" class="new-chat-btn" @click="handleCreate">
          <van-icon name="plus" size="16" />
          <span>新建对话</span>
        </button>
      </div>

      <!-- 会话列表 -->
      <div class="sheet-content">
        <template v-if="sortedSessions.length > 0">
          <div v-for="group in groupedSessions" :key="group.label" class="session-group">
            <div class="group-label">{{ group.label }}</div>
            <div class="session-list">
              <div
                v-for="session in group.sessions"
                :key="session.sessionId"
                :class="['session-card', { active: session.sessionId === activeSessionId }]"
                @click="handleSwitch(session)"
              >
                <div class="session-avatar">
                  <svg viewBox="0 0 32 32" class="avatar-svg">
                    <circle cx="16" cy="16" r="14" fill="#e8f5e9"/>
                    <path d="M10 16 L16 11 L22 16" stroke="#16a085" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round" fill="none"/>
                    <rect x="12" y="16" width="8" height="6" rx="0.5" fill="#16a085"/>
                    <rect x="15" y="18" width="2" height="4" rx="0.25" fill="#fff"/>
                  </svg>
                </div>
                <div class="session-info">
                  <div class="session-title">{{ session.title || '新对话' }}</div>
                  <div class="session-meta">
                    <span class="session-preview">{{ session.lastPreview || '暂无消息' }}</span>
                    <span class="session-time">{{ formatTime(session.lastActiveAt) }}</span>
                  </div>
                </div>
                <div class="session-actions">
                  <button type="button" class="action-btn" @click="handleRename(session, $event)">
                    <van-icon name="edit" size="14" />
                  </button>
                  <button type="button" class="action-btn delete" @click="handleDelete(session, $event)">
                    <van-icon name="delete-o" size="14" />
                  </button>
                </div>
              </div>
            </div>
          </div>
        </template>
        <div v-else class="empty-state">
          <van-icon name="chat-o" size="48" color="#ccc" />
          <p>暂无历史对话</p>
        </div>
      </div>

      <!-- 重命名弹窗 -->
      <van-dialog
        v-model:show="renameDialogVisible"
        title="修改标题"
        show-cancel-button
        :before-close="confirmRename"
      >
        <div style="padding: 16px">
          <van-field
            v-model="renameInput"
            placeholder="请输入新标题"
            maxlength="20"
            clearable
          />
        </div>
      </van-dialog>
    </div>
  </Transition>
</template>

<style scoped lang="scss">
.session-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  z-index: 1000;
}

.session-sheet {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: var(--ai-surface);
  border-radius: 20px 20px 0 0;
  max-height: 70vh;
  display: flex;
  flex-direction: column;
  z-index: 1001;
  box-shadow: 0 -4px 20px rgba(0, 0, 0, 0.15);
}

.sheet-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px solid var(--ai-border-light);
  flex-shrink: 0;
}

.sheet-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--ai-text);
  margin: 0;
}

.close-btn {
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--ai-text-secondary);
  border-radius: 50%;
  cursor: pointer;
  padding: 0;

  &:active {
    background: var(--ai-border-light);
  }
}

.sheet-actions {
  padding: 12px 16px;
  flex-shrink: 0;
}

.new-chat-btn {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 12px;
  background: linear-gradient(135deg, #16a085 0%, #1abc9c 100%);
  border: none;
  border-radius: 12px;
  color: #fff;
  font-size: 15px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;

  &:active {
    transform: scale(0.98);
    opacity: 0.9;
  }
}

.sheet-content {
  flex: 1;
  overflow-y: auto;
  padding: 0 16px 16px;
  -webkit-overflow-scrolling: touch;
}

.session-group {
  margin-bottom: 16px;
}

.group-label {
  font-size: 12px;
  color: var(--ai-text-tertiary);
  font-weight: 500;
  padding: 8px 0 6px;
  position: sticky;
  top: 0;
  background: var(--ai-surface);
}

.session-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.session-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  background: var(--ai-bg);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.15s ease;
  border: 1px solid transparent;

  &:active {
    transform: scale(0.98);
  }

  &.active {
    border-color: var(--ai-primary);
    background: var(--ai-primary-light);
  }
}

.session-avatar {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
}

.avatar-svg {
  width: 100%;
  height: 100%;
}

.session-info {
  flex: 1;
  min-width: 0;
}

.session-title {
  font-size: 14px;
  font-weight: 500;
  color: var(--ai-text);
  margin-bottom: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--ai-text-tertiary);
}

.session-preview {
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-time {
  flex-shrink: 0;
}

.session-actions {
  display: flex;
  gap: 4px;
  opacity: 0;
  transition: opacity 0.15s ease;
}

.session-card:active .session-actions,
.session-card:hover .session-actions {
  opacity: 1;
}

.action-btn {
  width: 28px;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--ai-text-secondary);
  border-radius: 6px;
  cursor: pointer;
  padding: 0;

  &:active {
    background: var(--ai-border-light);
  }

  &.delete {
    color: var(--ai-error);
  }
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 0;
  color: var(--ai-text-tertiary);

  p {
    margin: 12px 0 0;
    font-size: 14px;
  }
}

// 动画
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.25s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

.slide-up-enter-active,
.slide-up-leave-active {
  transition: transform 0.3s ease;
}

.slide-up-enter-from,
.slide-up-leave-to {
  transform: translateY(100%);
}

// 暗色模式
.dark {
  .session-sheet {
    background: var(--ai-surface-elevated);
  }

  .session-card {
    background: var(--ai-surface);
  }

  .group-label {
    background: var(--ai-surface-elevated);
  }
}
</style>
