<template>
  <button
    v-show="!panelVisible"
    type="button"
    class="ai-fab"
    @click="openPanel"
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

function updateDarkMode() {
  if (typeof window !== 'undefined' && window.matchMedia) {
    prefersDark.value = window.matchMedia('(prefers-color-scheme: dark)').matches
  }
}

onMounted(() => {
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
  right: 16px;
  bottom: calc(64px + env(safe-area-inset-bottom));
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

  &:active {
    transform: translateY(1px);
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
