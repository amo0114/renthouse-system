<template>
  <button
    v-show="!panelVisible"
    type="button"
    class="ai-fab"
    ref="fabRef"
    :style="fabStyle"
    @touchstart="onTouchStart"
    @touchmove="onTouchMove"
    @touchend="onTouchEnd"
    @click="onClickFab"
    aria-label="打开问问管家"
  >
    <span class="fab-online-dot"></span>
    <span class="fab-icon">
      <AiBrandIcon />
    </span>
    <span class="fab-label">问问管家</span>
  </button>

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
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { showToast } from 'vant'
import { getToken } from '@/utils/auth'
import { AiChatShell } from '@/modules/ai'
import AiBrandIcon from '@/modules/ai/components/AiBrandIcon.vue'

defineProps<{
  dark?: boolean
}>()

const supportsDvh =
  typeof CSS !== 'undefined' &&
  typeof CSS.supports === 'function' &&
  CSS.supports('height', '1dvh')

const popupStyle = { height: supportsDvh ? '85dvh' : '85vh' }

const prefersDark = ref(false)
const panelVisible = ref(false)
const isDarkMode = computed(() => prefersDark.value)
let colorSchemeMediaQuery: MediaQueryList | null = null

// --- Custom Draggable Logic ---
const fabRef = ref<HTMLElement | null>(null)
const position = ref({ x: -1, y: -1 })
const isDragging = ref(false)
let startX = 0
let startY = 0
let startPos = { x: 0, y: 0 }
const MARGIN = 16

const checkBounds = () => {
  if (!fabRef.value) return
  const w = window.innerWidth
  const h = window.innerHeight
  const bw = fabRef.value.offsetWidth || 116
  const bh = fabRef.value.offsetHeight || 48
  
  let { x, y } = position.value
  
  // X-axis: snap to left or right edge
  if (x + bw / 2 < w / 2) {
    x = MARGIN
  } else {
    x = w - bw - MARGIN
  }
  
  // Y-axis: keep within screen safe area (avoid top and bottom tab bar)
  if (y < MARGIN + 40) y = MARGIN + 40
  const maxY = h - bh - MARGIN - 60 
  if (y > maxY) y = maxY
  
  position.value = { x, y }
  localStorage.setItem('ai-fab-position', JSON.stringify(position.value))
}

const initPosition = () => {
  const saved = localStorage.getItem('ai-fab-position')
  if (saved) {
    try {
      const { x, y } = JSON.parse(saved)
      position.value = { x, y }
      // Brief delay to allow DOM to render to get correct dimensions
      setTimeout(checkBounds, 50)
      return
    } catch(e) {}
  }
  
  // Default position: bottom right, above tab bar
  const bw = 116
  const bh = 48
  position.value = {
    x: window.innerWidth - bw - MARGIN,
    y: window.innerHeight - bh - MARGIN - 80 
  }
}

const onTouchStart = (e: TouchEvent) => {
  isDragging.value = false
  const touch = e.touches[0]
  startX = touch.clientX
  startY = touch.clientY
  startPos = { ...position.value }
}

const onTouchMove = (e: TouchEvent) => {
  const touch = e.touches[0]
  const dx = touch.clientX - startX
  const dy = touch.clientY - startY
  
  if (Math.abs(dx) > 5 || Math.abs(dy) > 5) {
    isDragging.value = true
    if (e.cancelable) e.preventDefault()
  }
  
  if (isDragging.value) {
    position.value = {
      x: startPos.x + dx,
      y: startPos.y + dy
    }
  }
}

const onTouchEnd = () => {
  if (isDragging.value) {
    checkBounds()
  }
}

const fabStyle = computed(() => {
  if (position.value.x === -1) {
    return { 
      opacity: 0,
      pointerEvents: 'none' as const
    }
  }
  return {
    transform: `translate3d(${position.value.x}px, ${position.value.y}px, 0)`,
    transition: isDragging.value ? 'none' : 'transform 0.3s cubic-bezier(0.25, 0.8, 0.25, 1)'
  }
})

function updateDarkMode() {
  if (typeof window !== 'undefined' && window.matchMedia) {
    prefersDark.value = window.matchMedia('(prefers-color-scheme: dark)').matches
  }
}

onMounted(() => {
  initPosition()
  
  updateDarkMode()
  if (typeof window !== 'undefined' && window.matchMedia) {
    colorSchemeMediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
    colorSchemeMediaQuery.addEventListener('change', updateDarkMode)
  }
})

onBeforeUnmount(() => {
  if (colorSchemeMediaQuery) {
    colorSchemeMediaQuery.removeEventListener('change', updateDarkMode)
  }
})

function onClickFab(e: Event) {
  if (isDragging.value) {
    e.preventDefault()
    e.stopPropagation()
    // Reset drag flag shortly after touch end
    setTimeout(() => { isDragging.value = false }, 50)
    return
  }
  openPanel()
}

function openPanel() {
  if (!getToken()) {
    showToast('请先登录后使用问问管家')
    return
  }

  panelVisible.value = true
}

function onPanelClosed() {}
</script>

<style scoped lang="scss">
.ai-fab {
  position: fixed;
  top: 0;
  left: 0;
  margin: 0;
  z-index: 999;
  height: 48px;
  padding: 0 16px 0 12px;
  border-radius: 999px;
  border: 1px solid rgba(31, 91, 73, 0.16);
  background: rgba(255, 252, 247, 0.96);
  color: #224d40;
  display: inline-flex;
  align-items: center;
  gap: 10px;
  box-shadow: 0 10px 24px rgba(28, 42, 34, 0.12);
  backdrop-filter: blur(14px);
  -webkit-tap-highlight-color: transparent;
  cursor: pointer;
  will-change: transform;
  touch-action: none;

  &:active {
    box-shadow: 0 4px 12px rgba(28, 42, 34, 0.12);
  }
}

.fab-online-dot {
  position: absolute;
  top: 10px;
  right: 10px;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #2f8b64;
  box-shadow: 0 0 0 3px rgba(255, 252, 247, 0.92);
}

.fab-icon {
  width: 20px;
  height: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: currentColor;
  flex-shrink: 0;

  :deep(svg) {
    width: 20px;
    height: 20px;
  }
}

.fab-label {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.02em;
  white-space: nowrap;
}
</style>
