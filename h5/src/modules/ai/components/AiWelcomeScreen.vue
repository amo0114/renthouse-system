<script setup lang="ts">
/**
 * AI 对话模块 - 欢迎页组件
 */

import { computed, type PropType } from 'vue'
import AiBrandIcon from './AiBrandIcon.vue'

interface QuickQuestion {
  id: string
  text: string
  label: string
  icon?: string
}

type DisplayQuestion = Required<Pick<QuickQuestion, 'id' | 'text' | 'label' | 'icon'>>

const props = defineProps({
  questions: {
    type: Array as PropType<QuickQuestion[]>,
    default: () => []
  }
})

const emit = defineEmits<{
  select: [text: string]
}>()

const capabilityCards: DisplayQuestion[] = [
  { id: 'find', text: '想找通勤方便、5000元内的优质两居室', label: '精准找房', icon: 'search' },
  { id: 'schedule', text: '了解预约看房的完整流程与注意事项', label: '预约看房', icon: 'calendar-o' },
  { id: 'contract', text: '解读租赁合同中的法律条款与押金风险', label: '合同咨询', icon: 'notes-o' },
  { id: 'service', text: '咨询入住后的报修、续租及退租手续', label: '入住服务', icon: 'setting-o' }
]

const smartSuggestions = computed(() => {
  const hour = new Date().getHours()

  if (hour >= 7 && hour < 12) {
    return [
      { id: 's1', text: '今天有没有适合上班族通勤的房源？' },
      { id: 's2', text: '第一次看房，需要提前准备什么？' }
    ]
  }

  if (hour >= 12 && hour < 18) {
    return [
      { id: 's1', text: '帮我对比两套房子的租金和户型差异' },
      { id: 's2', text: '押一付三、整租、合租分别是什么意思？' }
    ]
  }

  return [
    { id: 's1', text: '晚上看房要重点留意哪些细节？' },
    { id: 's2', text: '租房过程中，哪些费用最容易被忽略？' }
  ]
})

const displayQuestions = computed<DisplayQuestion[]>(() => {
  if (props.questions.length === 0) return capabilityCards

  return props.questions.map((question, index) => {
    const fallback = capabilityCards[index % capabilityCards.length]
    return {
      id: question.id || fallback.id,
      text: question.text || fallback.text,
      label: question.label || fallback.label,
      icon: question.icon || fallback.icon
    }
  })
})
</script>

<template>
  <div class="ai-welcome-screen">
    <section class="welcome-hero">
      <div class="hero-brand">
        <div class="hero-icon">
          <AiBrandIcon />
        </div>
        <div class="hero-copy">
          <h2 class="hero-title">私人管家</h2>
          <p class="hero-subtitle">租房咨询更清楚，找房决策更省心</p>
        </div>
      </div>

      <p class="hero-intro">
        可以直接问我房源筛选、看房流程、合同条款、入住问题。
        我会尽量把信息整理得更清楚一些。
      </p>
    </section>

    <section class="welcome-section">
      <div class="section-head">
        <h3 class="section-title">专业场景建议</h3>
        <span class="section-meta">点击开启深度咨询</span>
      </div>

      <div class="scene-list">
        <button
          v-for="card in displayQuestions"
          :key="card.id"
          type="button"
          class="scene-item"
          @click="emit('select', card.text)"
        >
          <div class="scene-icon">
            <van-icon :name="card.icon" size="20" />
          </div>
          <div class="scene-content">
            <div class="scene-label">{{ card.label }}</div>
            <div class="scene-text">{{ card.text }}</div>
          </div>
          <van-icon name="arrow" class="scene-arrow" />
        </button>
      </div>
    </section>

    <section class="welcome-section">
      <div class="section-head">
        <h3 class="section-title">你可以这样问</h3>
        <span class="section-meta">更容易得到明确回复</span>
      </div>

      <div class="suggestion-list">
        <button
          v-for="item in smartSuggestions"
          :key="item.id"
          type="button"
          class="suggestion-item"
          @click="emit('select', item.text)"
        >
          <span class="suggestion-text">{{ item.text }}</span>
          <van-icon name="arrow" class="suggestion-arrow" />
        </button>
      </div>
    </section>

    <div class="welcome-footnote">
      房源咨询 · 看房安排 · 合同说明
    </div>
  </div>
</template>

<style scoped lang="scss">
.ai-welcome-screen {
  padding: 16px 16px 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.welcome-hero {
  padding: 16px;
  border-radius: 20px;
  background: linear-gradient(135deg, rgba(31, 91, 73, 0.04) 0%, rgba(255, 255, 255, 0) 100%);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.hero-brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.hero-icon {
  width: 40px;
  height: 40px;
  border-radius: 14px;
  background: var(--ai-primary-light);
  color: var(--ai-primary);
  box-shadow: 0 4px 12px rgba(31, 91, 73, 0.06);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;

  :deep(svg) {
    width: 22px;
    height: 22px;
  }
}

.hero-copy {
  min-width: 0;
  text-align: left;
}

.hero-title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--ai-text);
  letter-spacing: -0.01em;
}

.hero-subtitle {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--ai-text-secondary);
}

.hero-intro {
  margin: 10px 0 0;
  font-size: 13px;
  line-height: 1.5;
  color: var(--ai-text-secondary);
  max-width: 100%;
  opacity: 0.8;
}

.welcome-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.section-title {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--ai-text);
}

.section-meta {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  white-space: nowrap;
}

.scene-list {
  display: flex;
  flex-direction: column;
  background: var(--ai-surface);
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.03);
}

.scene-item {
  width: 100%;
  padding: 14px 16px;
  display: flex;
  align-items: center;
  gap: 12px;
  text-align: left;
  background: transparent;
  border: none;
  border-bottom: 1px solid #f1f3f5;
  transition: all 0.2s;

  &:last-child {
    border-bottom: none;
  }

  &:active {
    background: #f8f9fa;
  }
}

.scene-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  background: var(--ai-primary-light);
  color: var(--ai-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.scene-content {
  flex: 1;
  min-width: 0;
}

.scene-label {
  font-size: 13px;
  font-weight: 700;
  color: var(--ai-text);
}

.scene-text {
  font-size: 11px;
  color: var(--ai-text-tertiary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-top: 1px;
}

.scene-arrow {
  font-size: 14px;
  color: #d1d5db;
}

.suggestion-list {
  display: flex;
  flex-direction: column;
  background: var(--ai-surface);
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.03);
}

.suggestion-item {
  width: 100%;
  min-height: 48px;
  padding: 12px 16px;
  border: none;
  border-bottom: 1px solid #f1f3f5;
  background: transparent;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  text-align: left;
  color: var(--ai-text-secondary);
  transition: all 0.2s var(--ai-easing);

  &:last-child {
    border-bottom: none;
  }

  &:active {
    background: #f8f9fa;
    color: var(--ai-primary);
  }
}

.suggestion-text {
  line-height: 1.5;
}

.suggestion-arrow {
  flex-shrink: 0;
  font-size: 12px;
}

.welcome-footnote {
  text-align: center;
  font-size: 11px;
  color: var(--ai-text-tertiary);
  letter-spacing: 0.08em;
}
</style>
