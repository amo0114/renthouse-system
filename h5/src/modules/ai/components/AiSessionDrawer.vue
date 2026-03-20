<script setup lang="ts">
/**
 * AI 对话模块 - 会话抽屉组件
 */

import { ref, computed, watch, type PropType } from 'vue'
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

// 关闭抽屉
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
}

// 新建会话
function handleCreate() {
  emit('create')
}

// 重命名会话
function handleRename(session: AiSession) {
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
async function handleDelete(session: AiSession) {
  try {
    await showConfirmDialog({
      title: '删除会话',
      message: '确认删除该会话及所有消息？此操作不可恢复。'
    })
    emit('delete', session.sessionId)
  } catch {
    // 用户取消
  }
}

// 格式化时间
function formatTime(ts: number): string {
  if (!ts) return ''
  const d = new Date(ts)
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  const hh = String(d.getHours()).padStart(2, '0')
  const mi = String(d.getMinutes()).padStart(2, '0')
  return `${mm}-${dd} ${hh}:${mi}`
}
</script>

<template>
  <van-popup
    :show="visible"
    position="left"
    :style="{ width: '78%', height: '100%' }"
    closeable
    @update:show="emit('update:visible', $event)"
  >
    <div class="ai-session-drawer">
      <header class="drawer-header">
        <span class="drawer-title">历史会话</span>
        <van-button size="mini" type="primary" plain @click="handleCreate">
          新建
        </van-button>
      </header>

      <div class="session-list" v-if="sortedSessions.length > 0">
        <van-swipe-cell
          v-for="session in sortedSessions"
          :key="session.sessionId"
          class="session-swipe-item"
        >
          <div
            :class="['session-item', { active: session.sessionId === activeSessionId }]"
            @click="handleSwitch(session)"
          >
            <div class="session-main">
              <div class="session-item-title">
                {{ session.title || '新会话' }}
              </div>
              <div class="session-item-preview">
                {{ session.lastPreview || '暂无消息' }}
              </div>
              <div class="session-item-time">
                {{ formatTime(session.lastActiveAt) }}
              </div>
            </div>
          </div>
          <template #right>
            <van-button
              square
              type="primary"
              text="改名"
              class="swipe-action-btn"
              @click="handleRename(session)"
            />
            <van-button
              square
              type="danger"
              text="删除"
              class="swipe-action-btn"
              @click="handleDelete(session)"
            />
          </template>
        </van-swipe-cell>
      </div>

      <div v-else class="session-empty">
        暂无历史会话
      </div>

      <!-- 重命名弹窗 -->
      <van-dialog
        v-model:show="renameDialogVisible"
        title="修改会话标题"
        show-cancel-button
        :before-close="confirmRename"
      >
        <div style="padding: 16px">
          <van-field
            v-model="renameInput"
            placeholder="请输入新标题"
            maxlength="30"
            clearable
          />
        </div>
      </van-dialog>
    </div>
  </van-popup>
</template>

<style scoped lang="scss">
.ai-session-drawer {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: var(--ai-surface);
}

.drawer-header {
  height: 52px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 14px;
  border-bottom: 1px solid var(--ai-border);
  flex-shrink: 0;
}

.drawer-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ai-text);
}

.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
}

.session-item {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  padding: 10px;
  border-radius: 8px;
  border: 1px solid transparent;
  background: var(--ai-bg);
  cursor: pointer;
  transition: all var(--ai-transition-fast);

  &:active {
    transform: scale(0.98);
  }

  &.active {
    border-color: var(--ai-primary);
    background: var(--ai-primary-light);
  }
}

.session-swipe-item {
  margin-bottom: 8px;
}

.swipe-action-btn {
  height: 100%;
}

.session-main {
  flex: 1;
  min-width: 0;
}

.session-item-title {
  font-size: 13px;
  color: var(--ai-text);
  font-weight: 600;
  margin-bottom: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-item-preview {
  font-size: 12px;
  color: var(--ai-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-item-time {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  margin-top: 4px;
}

.session-empty {
  padding: 40px 0;
  text-align: center;
  font-size: 13px;
  color: var(--ai-text-tertiary);
}
</style>
