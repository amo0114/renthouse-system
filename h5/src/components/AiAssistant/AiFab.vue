<template>
  <!-- 悬浮球 -->
  <div
    v-show="!panelVisible"
    class="ai-fab"
    :style="fabStyle"
    @touchstart.prevent="onTouchStart"
    @touchmove.prevent="onTouchMove"
    @touchend.prevent="onTouchEnd"
    @click.stop="openPanel"
  >
    <span class="fab-icon">🤖</span>
  </div>

  <!-- 对话面板（从底部弹出） -->
  <van-popup
    v-model:show="panelVisible"
    position="bottom"
    round
    :style="popupStyle"
    :close-on-click-overlay="true"
    @closed="onPanelClosed"
  >
    <AiChatShell :dark="isDarkMode" @close="panelVisible = false" />
  </van-popup>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { getToken } from '@/utils/auth'
import { showToast } from 'vant'
import { AiChatShell } from '@/modules/ai'

// Props
defineProps<{
  /** 强制暗色模式（不传则自动检测系统偏好） */
  dark?: boolean
}>()

// dvh 支持检测（处理移动端键盘弹起时 viewport 变化）
const supportsDvh =
  typeof CSS !== 'undefined' &&
  typeof CSS.supports === 'function' &&
  CSS.supports('height', '1dvh')

const popupStyle = { height: supportsDvh ? '85dvh' : '85vh' }

// ---- 暗色模式检测 ----
const prefersDark = ref(false)
const isDarkMode = computed(() => prefersDark.value)

function updateDarkMode() {
  if (typeof window !== 'undefined' && window.matchMedia) {
    prefersDark.value = window.matchMedia('(prefers-color-scheme: dark)').matches
  }
}

onMounted(() => {
  updateDarkMode()
  if (typeof window !== 'undefined' && window.matchMedia) {
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
    mediaQuery.addEventListener('change', updateDarkMode)
  }
})

onBeforeUnmount(() => {
  if (typeof window !== 'undefined' && window.matchMedia) {
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
    mediaQuery.removeEventListener('change', updateDarkMode)
  }
})

// ---- 面板状态 ----
const panelVisible = ref(false)

const openPanel = () => {
  if (!getToken()) {
    showToast('请先登录后使用 AI 助手')
    return
  }
  panelVisible.value = true
}

const onPanelClosed = () => {}

// ---- 悬浮球拖拽 ----
const fabPos = reactive({ x: -1, y: -1 })
const dragging = ref(false)
let startX = 0
let startY = 0
let startPosX = 0
let startPosY = 0
let hasMoved = false

const fabStyle = computed(() => {
  if (fabPos.x < 0 || fabPos.y < 0) {
    return { right: '16px', bottom: '90px', position: 'fixed' }
  }
  return {
    left: fabPos.x + 'px',
    top: fabPos.y + 'px',
    position: 'fixed'
  }
})

const onTouchStart = (e: TouchEvent) => {
  const touch = e.touches[0]
  const fab = e.currentTarget as HTMLElement
  const rect = fab.getBoundingClientRect()
  startX = touch.clientX
  startY = touch.clientY
  startPosX = rect.left
  startPosY = rect.top
  hasMoved = false
  dragging.value = true
}

const onTouchMove = (e: TouchEvent) => {
  if (!dragging.value) return
  const touch = e.touches[0]
  const dx = touch.clientX - startX
  const dy = touch.clientY - startY
  if (Math.abs(dx) > 3 || Math.abs(dy) > 3) {
    hasMoved = true
  }
  const size = 48
  const maxX = window.innerWidth - size
  const maxY = window.innerHeight - size
  fabPos.x = Math.max(0, Math.min(maxX, startPosX + dx))
  fabPos.y = Math.max(0, Math.min(maxY, startPosY + dy))
}

const onTouchEnd = () => {
  dragging.value = false
  if (!hasMoved) {
    openPanel()
    return
  }
  const midX = window.innerWidth / 2
  if (fabPos.x + 24 < midX) {
    fabPos.x = 8
  } else {
    fabPos.x = window.innerWidth - 56
  }
}
</script>

<style scoped lang="scss">
.ai-fab {
  z-index: 999;
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: linear-gradient(135deg, #16a085, #1abc9c);
  box-shadow: 0 4px 12px rgba(22, 160, 133, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  user-select: none;
  -webkit-tap-highlight-color: transparent;
  transition: box-shadow 0.2s;

  &:active {
    box-shadow: 0 2px 8px rgba(22, 160, 133, 0.6);
  }

  .fab-icon {
    font-size: 24px;
    line-height: 1;
  }
}
</style>
