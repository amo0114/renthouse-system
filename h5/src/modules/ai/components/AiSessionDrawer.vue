<script setup lang="ts">
/**
 * AI 对话模块 - 历史会话抽屉
 */

import { computed, ref, type PropType } from 'vue'
import { showConfirmDialog, showToast } from 'vant'
import type { AiSession, StreamPhase } from '../domain/types'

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
    type: String as PropType<string | null>,
    default: null
  },
  order: {
    type: Array as PropType<string[]>,
    default: () => []
  },
  phase: {
    type: String as PropType<StreamPhase>,
    default: 'idle'
  }
})

const emit = defineEmits<{
  'update:visible': [value: boolean]
  switch: [sessionId: string]
  create: []
  rename: [sessionId: string, title: string]
  delete: [sessionId: string]
}>()

const activeStatusText = computed(() => {
  if (props.phase === 'streaming') return 'AI 正在回复...'
  if (props.phase === 'sending') return '正在发送...'
  if (props.phase === 'session_preparing') return '正在创建会话...'
  if (props.phase === 'history_loading') return '正在加载历史...'
  return '当前活跃'
})

const isBusy = computed(() => ['streaming', 'sending', 'session_preparing', 'history_loading'].includes(props.phase))

const renameDialogVisible = ref(false)
const renameInput = ref('')
const moreActionsVisible = ref(false)

let renamingSession: AiSession | null = null
let actionSession: AiSession | null = null

const sessionActionOptions = [
  { name: '重命名', key: 'rename' },
  { name: '删除', key: 'delete', color: '#c55442' }
]

const sortedSessions = computed(() => {
  const orderMap = new Map(props.order.map((id, index) => [id, index]))
  return [...props.sessions].sort((a, b) => {
    const orderA = orderMap.get(a.sessionId) ?? Infinity
    const orderB = orderMap.get(b.sessionId) ?? Infinity
    return orderA - orderB
  })
})

const activeSession = computed(() => {
  return props.sessions.find(s => s.sessionId === props.activeSessionId)
})

const historySessions = computed(() => {
  return sortedSessions.value.filter(s => s.sessionId !== props.activeSessionId)
})

const groupedSessions = computed(() => {
  const today: AiSession[] = []
  const yesterday: AiSession[] = []
  const earlier: AiSession[] = []
  const now = new Date()
  const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const yesterdayStart = todayStart - 24 * 60 * 60 * 1000

  historySessions.value.forEach((session) => {
    const ts = session.lastActiveAt
    if (!ts || Number.isNaN(ts) || ts <= 0) {
      earlier.push(session)
      return
    }

    if (ts >= todayStart) {
      today.push(session)
      return
    }

    if (ts >= yesterdayStart) {
      yesterday.push(session)
      return
    }

    earlier.push(session)
  })

  return [
    { label: '今天', sessions: today },
    { label: '昨天', sessions: yesterday },
    { label: '更早', sessions: earlier }
  ].filter((group) => group.sessions.length > 0)
})

function getIntentTag(session: AiSession) {
  const text = (session.title + session.lastPreview).toLowerCase()
  if (text.includes('找房') || text.includes('预算') || text.includes('通勤') || text.includes('房源')) return { label: '找房', color: '#1f5b49' }
  if (text.includes('合同') || text.includes('条款') || text.includes('押金') || text.includes('签')) return { label: '合同', color: '#b8873f' }
  if (text.includes('看房') || text.includes('预约') || text.includes('流程')) return { label: '看房', color: '#2b6351' }
  if (text.includes('报修') || text.includes('续租') || text.includes('入住')) return { label: '入住', color: '#526057' }
  return { label: '咨询', color: '#8a938c' }
}

function handleClose() {
  emit('update:visible', false)
}

function handleSwitch(session: AiSession) {
  if (session.sessionId === props.activeSessionId) {
    handleClose()
    return
  }

  emit('switch', session.sessionId)
  handleClose()
}

function handleCreate() {
  emit('create')
  handleClose()
}

function handleMoreActions(session: AiSession, event: Event) {
  event.stopPropagation()
  actionSession = session
  moreActionsVisible.value = true
}

async function handleActionSelect(action: { key?: string }) {
  const session = actionSession
  actionSession = null
  moreActionsVisible.value = false

  if (!session) return

  if (action.key === 'rename') {
    renamingSession = session
    renameInput.value = session.title || ''
    renameDialogVisible.value = true
    return
  }

  if (action.key === 'delete') {
    await confirmDelete(session)
  }
}

async function confirmDelete(session: AiSession) {
  try {
    await showConfirmDialog({
      title: '删除历史咨询',
      message: '删除后当前咨询记录无法恢复',
      confirmButtonColor: '#c55442'
    })
    emit('delete', session.sessionId)
  } catch {
    // ignore cancel
  }
}

async function confirmRename(action: string): Promise<boolean> {
  if (action !== 'confirm') return true

  const title = renameInput.value.trim()
  if (!title) {
    showToast('请输入名称')
    return false
  }

  if (renamingSession) {
    emit('rename', renamingSession.sessionId, title)
  }
  renamingSession = null
  return true
}

function formatTime(ts: number): string {
  if (!ts || Number.isNaN(ts) || ts <= 0) return ''

  const date = new Date(ts)
  if (Number.isNaN(date.getTime())) return ''

  const now = new Date()
  const hour = String(date.getHours()).padStart(2, '0')
  const minute = String(date.getMinutes()).padStart(2, '0')

  if (date.toDateString() === now.toDateString()) {
    return `${hour}:${minute}`
  }

  return `${date.getMonth() + 1}/${date.getDate()}`
}
</script>

<template>
  <Transition name="fade">
    <div v-if="visible" class="session-overlay" @click="handleClose"></div>
  </Transition>

  <Transition name="slide-up">
    <div v-if="visible" class="session-drawer">
      <div class="drawer-header">
        <div class="drawer-title-group">
          <h3 class="drawer-title">历史咨询</h3>
          <p class="drawer-subtitle">查找过往记录或继续咨询</p>
        </div>
        <div class="header-actions">
          <button type="button" class="header-new-btn" title="开始新咨询" @click="handleCreate">
            <van-icon name="plus" size="18" />
          </button>
          <button type="button" class="drawer-close-btn" @click="handleClose">
            <van-icon name="cross" size="18" />
          </button>
        </div>
      </div>

      <div class="drawer-content">
        <!-- 当前正在进行的咨询 -->
        <section v-if="activeSession" class="active-session-section">
          <div class="section-label">当前咨询</div>
          <div
            class="session-row active"
            role="button"
            tabindex="0"
            @click="handleSwitch(activeSession)"
          >
            <div class="row-main">
              <div class="row-top">
                <div class="row-title-box">
                  <span class="status-dot" :class="{ busy: isBusy }"></span>
                  <span class="row-title">{{ activeSession.title || '私人管家咨询' }}</span>
                </div>
                <span class="row-status">{{ activeStatusText }}</span>
              </div>
              <p class="row-preview">{{ activeSession.lastPreview || '已准备就绪，请开始提问' }}</p>
              <div class="row-bottom">
                <div class="row-tags">
                  <span
                    class="intent-tag"
                    :style="{ backgroundColor: getIntentTag(activeSession).color + '1a', color: getIntentTag(activeSession).color }"
                  >
                    {{ getIntentTag(activeSession).label }}
                  </span>
                </div>
                <span class="row-time">{{ formatTime(activeSession.lastActiveAt) }}</span>
              </div>
            </div>
          </div>
        </section>

        <!-- 历史档案列表 -->
        <template v-if="historySessions.length > 0">
          <section
            v-for="group in groupedSessions"
            :key="group.label"
            class="session-group"
          >
            <div class="group-label">{{ group.label }}</div>

            <div class="session-list">
              <div
                v-for="session in group.sessions"
                :key="session.sessionId"
                class="session-row"
                @click="handleSwitch(session)"
              >
                <div class="row-main">
                  <div class="row-top">
                    <span class="row-title">{{ session.title || '咨询记录' }}</span>
                    <span class="row-time">{{ formatTime(session.lastActiveAt) }}</span>
                  </div>
                  <p class="row-preview">{{ session.lastPreview || '无内容预览' }}</p>
                  <div class="row-bottom">
                    <div class="row-tags">
                      <span
                        class="intent-tag"
                        :style="{ backgroundColor: getIntentTag(session).color + '1a', color: getIntentTag(session).color }"
                      >
                        {{ getIntentTag(session).label }}
                      </span>
                    </div>
                    <button
                      type="button"
                      class="row-more-btn"
                      @click.stop="handleMoreActions(session, $event)"
                    >
                      <van-icon name="ellipsis" />
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </section>
        </template>

        <div v-else class="archive-empty">
          <div class="empty-line"></div>
          <p>{{ activeSession ? '暂无更多历史档案' : '还没有咨询记录' }}</p>
        </div>
      </div>

      <van-dialog
        v-model:show="renameDialogVisible"
        title="重命名咨询"
        show-cancel-button
        :before-close="confirmRename"
      >
        <div class="rename-dialog-body">
          <van-field
            v-model="renameInput"
            placeholder="请输入新的咨询名称"
            maxlength="24"
            clearable
          />
        </div>
      </van-dialog>

      <van-action-sheet
        v-model:show="moreActionsVisible"
        :actions="sessionActionOptions"
        cancel-text="取消"
        @select="handleActionSelect"
      />
    </div>
  </Transition>
</template>

<style scoped lang="scss">
.session-drawer {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  max-height: 85vh;
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border-radius: 24px 24px 0 0;
  box-shadow: 0 -12px 42px rgba(0, 0, 0, 0.1);
  z-index: 1001;
  overflow: hidden;
}

.drawer-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22px 20px 18px;
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(12px);
  position: sticky;
  top: 0;
  z-index: 10;
  border-bottom: 1px solid rgba(0, 0, 0, 0.03);
}

.drawer-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--ai-text);
}

.drawer-subtitle {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--ai-text-tertiary);
  font-weight: 500;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-new-btn,
.drawer-close-btn {
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 50%;
  background: #f1f3f5;
  color: var(--ai-text-secondary);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s;

  &:active {
    background: #e9ecef;
    transform: scale(0.9);
  }
}

.header-new-btn {
  background: var(--ai-primary-light);
  color: var(--ai-primary);
}

.drawer-content {
  flex: 1;
  overflow-y: auto;
  padding: 0 0 calc(24px + env(safe-area-inset-bottom));
}

.section-label {
  padding: 20px 20px 10px;
  font-size: 11px;
  font-weight: 700;
  color: var(--ai-text-tertiary);
  text-transform: uppercase;
  letter-spacing: 0.1em;
}

.session-row {
  padding: 16px 20px;
  border-bottom: 1px solid rgba(0, 0, 0, 0.04);
  transition: all 0.2s;
  position: relative;

  &:active {
    background: #f8f9fa;
  }

  &::before {
    content: "";
    position: absolute;
    left: 0;
    top: 50%;
    transform: translateY(-50%) scaleX(0);
    width: 4px;
    height: 32px;
    background: var(--ai-primary);
    border-radius: 0 4px 4px 0;
    transition: all 0.3s cubic-bezier(0.34, 1.56, 0.64, 1);
    transform-origin: left;
  }

  &.active {
    background: rgba(31, 91, 73, 0.02);
    border-bottom-color: rgba(31, 91, 73, 0.08);
    
    &::before {
      transform: translateY(-50%) scaleX(1);
    }
    
    .row-title {
      color: var(--ai-primary);
    }
  }
}

.row-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.row-title-box {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 0;
}

.status-dot {
  width: 6px;
  height: 6px;
  background: #2f8b64;
  border-radius: 50%;
  flex-shrink: 0;

  &.busy {
    background: #b8873f;
    box-shadow: 0 0 8px rgba(184, 135, 63, 0.4);
    animation: pulse 1.5s infinite;
  }
}

.row-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--ai-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.row-status {
  font-size: 10px;
  font-weight: 600;
  color: var(--ai-primary);
  text-transform: uppercase;
  margin-left: 12px;
  opacity: 0.8;
}

.row-preview {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--ai-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  opacity: 0.8;
}

.row-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.row-tags {
  display: flex;
  align-items: center;
  gap: 8px;
}

.intent-tag {
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 10px;
  font-weight: 700;
}

.row-time {
  font-size: 11px;
  color: var(--ai-text-tertiary);
}

.row-more-btn {
  width: 24px;
  height: 24px;
  border: none;
  background: transparent;
  color: var(--ai-text-tertiary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;

  &:active {
    color: var(--ai-primary);
  }
}

.archive-empty {
  padding: 40px 20px;
  text-align: center;
  color: var(--ai-text-tertiary);
  font-size: 12px;

  .empty-line {
    width: 40px;
    height: 2px;
    background: #f1f3f5;
    margin: 0 auto 12px;
  }
}

@keyframes pulse {
  0% { transform: scale(0.9); opacity: 0.6; }
  50% { transform: scale(1.1); opacity: 1; }
  100% { transform: scale(0.9); opacity: 0.6; }
}

.fade-enter-active, .fade-leave-active { transition: opacity 0.24s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

.slide-up-enter-active, .slide-up-leave-active { 
  transition: transform 0.3s cubic-bezier(0.22, 1, 0.36, 1); 
}
.slide-up-enter-from, .slide-up-leave-to { transform: translateY(100%); }

</style>
