<script setup lang="ts">
/**
 * AI 对话模块 - 欢迎页组件
 */

import { type PropType } from 'vue'

interface QuickQuestion {
  id: string
  text: string
  label: string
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

// 默认快捷问题
const defaultQuestions: QuickQuestion[] = [
  { id: 'q1', text: '帮我找朝阳区两室一厅5000以内的房子', label: '找房推荐' },
  { id: 'q2', text: '押一付三是什么意思？', label: '租房问答' },
  { id: 'q3', text: '怎么预约看房？', label: '预约指引' },
  { id: 'q4', text: '租房签合同要注意什么？', label: '合同须知' },
  { id: 'q5', text: '杭州有哪些便宜的房源？', label: '城市找房' },
  { id: 'q6', text: '报修流程是怎样的？', label: '报修指南' }
]

const displayQuestions = props.questions.length > 0 ? props.questions : defaultQuestions

function handleSelect(question: QuickQuestion) {
  emit('select', question.text)
}
</script>

<template>
  <div class="ai-welcome-screen">
    <div class="msg-item ai">
      <span class="msg-avatar">🤖</span>
      <div class="msg-bubble ai welcome-bubble">
        <div class="welcome-header">
          <span class="welcome-wave">👋</span>
          <span class="welcome-title">你好！我是小寓</span>
        </div>
        <div class="welcome-desc">你的智能租房助手，有什么可以帮你？</div>
        <div class="quick-tags">
          <button
            v-for="q in displayQuestions"
            :key="q.id"
            type="button"
            class="quick-tag"
            @click="handleSelect(q)"
          >
            {{ q.label }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.ai-welcome-screen {
  padding: 8px 0;
}

.msg-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.msg-avatar {
  flex-shrink: 0;
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  border-radius: 50%;
  background: var(--ai-surface);
}

.msg-bubble {
  max-width: 78%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;

  &.ai {
    background: var(--ai-surface);
    color: var(--ai-text);
    border-top-left-radius: 4px;
    box-shadow: 0 1px 3px var(--ai-shadow);
  }
}

.welcome-bubble {
  .welcome-header {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 6px;
  }

  .welcome-wave {
    font-size: 20px;
    animation: wave-hand 2s ease-in-out infinite;
    transform-origin: 70% 70%;
    display: inline-block;
  }

  .welcome-title {
    font-size: 16px;
    font-weight: 700;
    color: var(--ai-text);
  }

  .welcome-desc {
    font-size: 13px;
    color: var(--ai-text-secondary);
    margin-bottom: 12px;
  }
}

@keyframes wave-hand {
  0%, 100% { transform: rotate(0deg); }
  15% { transform: rotate(14deg); }
  30% { transform: rotate(-8deg); }
  45% { transform: rotate(14deg); }
  60% { transform: rotate(-4deg); }
  75% { transform: rotate(10deg); }
  85% { transform: rotate(0deg); }
}

.quick-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.quick-tag {
  display: inline-flex;
  align-items: center;
  padding: 8px 14px;
  min-height: 44px;
  font-size: 12px;
  color: var(--ai-primary);
  background: var(--ai-primary-light);
  border: none;
  border-radius: 14px;
  cursor: pointer;
  transition: all var(--ai-transition-fast);
  box-sizing: border-box;

  &:active {
    background: var(--ai-primary);
    color: #fff;
  }
}
</style>
