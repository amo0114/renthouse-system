<template>
  <div :class="['task-card', status]" @click="$emit('edit')">
    <div class="task-icon-box" :class="`status-${status}`">
      <van-icon :name="taskIcon" />
    </div>
    
    <div class="task-info">
      <div class="task-header">
        <h3 class="title">{{ title }}</h3>
        <van-icon v-if="status === 'completed'" name="success" class="completed-check" />
      </div>
      <p class="desc">{{ desc }}</p>
    </div>

    <div class="task-action">
      <span class="status-label" v-if="status === 'completed'">已完成</span>
      <span class="status-label highlight" v-else-if="status === 'in_progress'">{{ label || '进行中' }}</span>
      <van-icon name="arrow" class="action-arrow" v-else />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  taskKey: { type: String, required: true },
  title: { type: String, required: true },
  desc: { type: String, required: true },
  status: { type: String, default: 'not_started' },
  label: { type: String, default: '' }
});

defineEmits(['edit']);

const taskIcon = computed(() => {
  const iconMap = {
    'identity': 'shop-o',
    'structure': 'apps-o',
    'rules': 'notes-o',
    'attraction': 'points'
  };
  return iconMap[props.taskKey] || 'edit';
});
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.task-card {
  background: #fff;
  margin: 0 $spacing-md $spacing-sm;
  padding: $spacing-md;
  border-radius: $border-radius-md;
  display: flex;
  align-items: center;
  border: 1px solid transparent;
  transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.02);

  &:active { 
    background: $background-color; 
    transform: scale(0.98); 
  }

  &.completed {
    background: #fafafa;
    border-color: rgba($success-color, 0.05);
    .title { color: $text-color-secondary; font-weight: 500; }
  }

  &.in_progress {
    border-left: 3px solid $warning-color;
    background: #fff;
    box-shadow: 0 4px 12px rgba($warning-color, 0.08);
  }

  .task-icon-box {
    width: 40px; 
    height: 40px; 
    border-radius: 12px;
    display: flex; 
    align-items: center; 
    justify-content: center;
    margin-right: 12px; 
    font-size: 20px;
    flex-shrink: 0;

    &.status-not_started { background: #f5f5f5; color: #bbb; }
    &.status-in_progress { background: rgba($warning-color, 0.1); color: $warning-color; }
    &.status-completed { background: rgba($success-color, 0.1); color: $success-color; }
  }

  .task-info {
    flex: 1;
    overflow: hidden;
    
    .task-header {
      display: flex;
      align-items: center;
      gap: 6px;
      margin-bottom: 2px;
      
      .title { 
        font-size: 15px; 
        font-weight: 600; 
        color: $text-color;
        margin: 0;
      }
      
      .completed-check {
        color: $success-color;
        font-size: 14px;
      }
    }
    
    .desc { 
      font-size: 12px; 
      color: $text-color-secondary; 
      margin: 0;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }

  .task-action {
    margin-left: 12px;
    display: flex;
    align-items: center;
    
    .status-label {
      font-size: 12px;
      color: $text-color-placeholder;
      
      &.highlight {
        color: $warning-color;
        font-weight: 600;
      }
    }
    
    .action-arrow {
      color: $text-color-placeholder;
      font-size: 14px;
    }
  }
}
</style>
