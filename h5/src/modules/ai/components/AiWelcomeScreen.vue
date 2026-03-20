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
        <svg viewBox="0 0 48 48" class="avatar-icon">
          <!-- 房子底座 -->
          <rect x="14" y="26" width="20" height="16" rx="2" fill="#16a085"/>
          <!-- 屋顶 -->
          <path d="M8 26 L24 12 L40 26" stroke="#0e7c62" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" fill="none"/>
          <!-- 门 -->
          <rect x="21" y="32" width="6" height="10" rx="1" fill="#fff"/>
          <!-- 窗户 -->
          <rect x="16" y="28" width="4" height="4" rx="0.5" fill="#fff" opacity="0.9"/>
          <rect x="28" y="28" width="4" height="4" rx="0.5" fill="#fff" opacity="0.9"/>
          <!-- 烟囱 -->
          <rect x="32" y="14" width="3" height="6" rx="0.5" fill="#0e7c62"/>
        </svg>
      </div>
      <div class="hero-content">
        <h2 class="hero-title">小寓助手</h2>
        <p class="hero-subtitle">帮你找到理想的家</p>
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
          <span class="suggestion-text">{{ item.text }}</span>
          <van-icon name="arrow" size="12" class="suggestion-arrow" />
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
  padding: 20px 16px;
  display: flex;
  flex-direction: column;
  gap: 24px;
}

// 品牌区域
.welcome-hero {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  background: linear-gradient(135deg, #e8f5e9 0%, #f1f8f4 100%);
  border-radius: 20px;
  border: 1px solid rgba(22, 160, 133, 0.1);
}

.hero-avatar {
  width: 52px;
  height: 52px;
  flex-shrink: 0;
  background: linear-gradient(135deg, #16a085 0%, #1abc9c 100%);
  border-radius: 16px;
  padding: 6px;

  .avatar-svg {
    width: 100%;
    height: 100%;
  }
}

.hero-content {
  flex: 1;
  min-width: 0;
}

.hero-title {
  font-size: 18px;
  font-weight: 700;
  color: #1a1a1a;
  margin: 0 0 3px 0;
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
  padding-left: 2px;
}

// 能力卡片
.capability-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}

.capability-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 18px 14px;
  background: var(--ai-surface);
  border: 1px solid var(--ai-border-light);
  border-radius: 16px;
  cursor: pointer;
  transition: all 0.2s ease;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.04);

  &:active {
    transform: scale(0.97);
    box-shadow: none;
    border-color: var(--ai-primary);
  }
}

.card-icon {
  font-size: 28px;
  line-height: 1;
}

.card-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--ai-text);
  text-align: center;
  line-height: 1.3;
}

// 智能建议
.suggestion-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.suggestion-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 14px 16px;
  background: var(--ai-surface);
  border: 1px solid var(--ai-border-light);
  border-radius: 14px;
  cursor: pointer;
  transition: all 0.2s ease;
  text-align: left;

  &:active {
    background: var(--ai-primary-light);
    border-color: var(--ai-primary);
  }
}

.suggestion-text {
  flex: 1;
  font-size: 14px;
  color: var(--ai-text);
  line-height: 1.4;
}

.suggestion-arrow {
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
  padding-top: 4px;
}

// 暗色模式适配
.dark {
  .welcome-hero {
    background: linear-gradient(135deg, #1a3a35 0%, #1e2e2c 100%);
    border-color: rgba(26, 188, 156, 0.2);
  }

  .hero-title {
    color: #e0e0e0;
  }

  .hero-subtitle {
    color: #a0a0a0;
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
