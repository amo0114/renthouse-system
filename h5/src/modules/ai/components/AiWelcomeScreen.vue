<script setup lang="ts">
/**
 * AI 对话模块 - 欢迎页组件
 *
 * 友好亲和风格：能力卡片 + 智能建议
 */

import { ref, computed } from 'vue'

interface QuickQuestion {
  id: string
  text: string
  label: string
  icon: string
  color: string
}

const props = defineProps({
  questions: {
    type: Array as PropType<QuickQuestion[]>,
    default: () => []
  }
})

const emit = defineEmits<{
  select: [text: string]
}>()

// 能力卡片配置
const capabilityCards: QuickQuestion[] = [
  { id: 'find', text: '帮我找朝阳区两室一厅5000以内的房子', label: '智能找房', icon: '🏠', color: '#4CAF50' },
  { id: 'book', text: '怎么预约看房？', label: '预约看房', icon: '📅', color: '#2196F3' },
  { id: 'contract', text: '租房签合同要注意什么？', label: '合同咨询', icon: '📝', color: '#FF9800' },
  { id: 'repair', text: '报修流程是怎样的？', label: '报修申请', icon: '🔧', color: '#9C27B0' }
]

// 智能建议（根据时间动态调整）
const smartSuggestions = computed(() => {
  const hour = new Date().getHours()
  if (hour >= 7 && hour < 12) {
    return [
      { id: 's1', text: '今天有合适的房源推荐吗？', label: '早安找房' },
      { id: 's2', text: '周末看房需要注意什么？', label: '看房贴士' }
    ]
  } else if (hour >= 12 && hour < 18) {
    return [
      { id: 's1', text: '帮我对比一下这几个房源', label: '房源对比' },
      { id: 's2', text: '这个价格合理吗？', label: '价格分析' }
    ]
  } else {
    return [
      { id: 's1', text: '附近的房源有哪些？', label: '周边搜索' },
      { id: 's2', text: '租客权益有哪些？', label: '权益了解' }
    ]
  }
})

const displayQuestions = props.questions.length > 0 ? props.questions : capabilityCards

function handleCardClick(card: QuickQuestion) {
  emit('select', card.text)
}

function handleSuggestionClick(suggestion: { text: string }) {
  emit('select', suggestion.text)
}
</script>

<template>
  <div class="ai-welcome">
    <!-- 品牌区域 -->
    <div class="welcome-hero">
      <div class="hero-avatar">
        <svg viewBox="0 0 40 40" class="avatar-icon">
          <circle cx="20" cy="20" r="18" fill="url(#gradient)" />
          <path d="M13 20c0-3.866 3.134-7 7-7s7 3.134 7 7" stroke="#fff" stroke-width="2.5" stroke-linecap="round" fill="none"/>
          <circle cx="14" cy="16" r="2" fill="#fff"/>
          <circle cx="26" cy="16" r="2" fill="#fff"/>
          <defs>
            <linearGradient id="gradient" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stop-color="#16a085"/>
              <stop offset="100%" stop-color="#1abc9c"/>
            </linearGradient>
          </defs>
        </svg>
      </div>
      <div class="hero-content">
        <h2 class="hero-title">小寓助手</h2>
        <p class="hero-subtitle">你的智能租房顾问</p>
      </div>
    </div>

    <!-- 能力卡片 -->
    <div class="capability-section">
      <h3 class="section-title">我能帮你做什么</h3>
      <div class="capability-grid">
        <button
          v-for="card in displayQuestions"
          :key="card.id"
          type="button"
          class="capability-card"
          :style="{ '--card-color': card.color || '#16a085' }"
          @click="handleCardClick(card)"
        >
          <span class="card-icon">{{ card.icon }}</span>
          <span class="card-label">{{ card.label }}</span>
        </button>
      </div>
    </div>

    <!-- 智能建议 -->
    <div class="suggestion-section">
      <h3 class="section-title">猜你想问</h3>
      <div class="suggestion-list">
        <button
          v-for="item in smartSuggestions"
          :key="item.id"
          type="button"
          class="suggestion-item"
          @click="handleSuggestionClick(item)"
        >
          <span class="suggestion-icon">💡</span>
          <span class="suggestion-text">{{ item.text }}</span>
          <span class="suggestion-arrow">›</span>
        </button>
      </div>
    </div>

    <!-- 底部提示 -->
    <p class="welcome-hint">输入问题开始对话，或点击上方卡片快速开始</p>
  </div>
</template>

<script lang="ts">
import type { PropType } from 'vue'
</script>

<style scoped lang="scss">
.ai-welcome {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

// 品牌区域
.welcome-hero {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  background: linear-gradient(135deg, #e8f5e9 0%, #e0f2f1 100%);
  border-radius: 16px;
}

.hero-avatar {
  width: 48px;
  height: 48px;
  flex-shrink: 0;
}

.avatar-icon {
  width: 100%;
  height: 100%;
}

.hero-content {
  flex: 1;
  min-width: 0;
}

.hero-title {
  font-size: 18px;
  font-weight: 700;
  color: #1a1a1a;
  margin: 0 0 4px 0;
  line-height: 1.2;
}

.hero-subtitle {
  font-size: 13px;
  color: #666;
  margin: 0;
  line-height: 1.4;
}

// 通用标题
.section-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--ai-text);
  margin: 0 0 12px 0;
  line-height: 1.3;
}

// 能力卡片
.capability-section {
  // 标题样式共用
}

.capability-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
}

.capability-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 12px;
  background: var(--ai-surface);
  border: 1px solid var(--ai-border-light);
  border-radius: 14px;
  cursor: pointer;
  transition: all 0.2s ease;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04);

  &:active {
    transform: scale(0.97);
    box-shadow: none;
  }
}

.card-icon {
  font-size: 24px;
  line-height: 1;
}

.card-label {
  font-size: 12px;
  font-weight: 500;
  color: var(--ai-text);
  text-align: center;
  line-height: 1.3;
}

// 智能建议
.suggestion-section {
  // 标题样式共用
}

.suggestion-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.suggestion-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 12px 14px;
  background: var(--ai-surface);
  border: 1px solid var(--ai-border-light);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.2s ease;
  text-align: left;

  &:active {
    background: var(--ai-primary-light);
    border-color: var(--ai-primary);
  }
}

.suggestion-icon {
  font-size: 16px;
  flex-shrink: 0;
}

.suggestion-text {
  flex: 1;
  font-size: 13px;
  color: var(--ai-text);
  line-height: 1.4;
}

.suggestion-arrow {
  font-size: 16px;
  color: var(--ai-text-tertiary);
  flex-shrink: 0;
}

// 底部提示
.welcome-hint {
  font-size: 12px;
  color: var(--ai-text-tertiary);
  text-align: center;
  margin: 0;
  line-height: 1.5;
}

// 暗色模式适配
.dark {
  .welcome-hero {
    background: linear-gradient(135deg, #1a3a35 0%, #1e2e2c 100%);
  }

  .hero-title {
    color: #e0e0e0;
  }

  .capability-card {
    background: var(--ai-surface-elevated);
    border-color: var(--ai-border);
  }

  .suggestion-item {
    background: var(--ai-surface-elevated);
    border-color: var(--ai-border);
  }
}
</style>
