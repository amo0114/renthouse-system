<template>
  <div class="operation-bar">
    <div class="left-actions">
      <van-button 
        v-if="!isEdit" 
        plain 
        round 
        class="draft-btn" 
        @click="$emit('saveDraft')"
      >
        保存草稿
      </van-button>
    </div>
    
    <div class="right-actions">
      <van-button 
        type="primary" 
        round 
        class="submit-btn" 
        :loading="submitting"
        :disabled="progress < 100"
        @click="$emit('submit')"
      >
        提交审核
      </van-button>
    </div>
  </div>
</template>

<script setup>
defineProps({
  isEdit: { type: Boolean, default: false },
  submitting: { type: Boolean, default: false },
  progress: { type: Number, default: 0 }
});

defineEmits(['saveDraft', 'submit']);
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.operation-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  height: 64px;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  box-shadow: 0 -2px 10px rgba(0,0,0,0.05);
  z-index: 100;

  .left-actions, .right-actions {
    display: flex;
    gap: 12px;
    flex: 1;
  }

  .right-actions {
    justify-content: flex-end;
  }

  .van-button {
    height: 44px;
    min-width: 120px;
    padding: 0 24px;
    font-size: 15px;
    font-weight: 600;
  }
}
</style>
