<template>
  <div v-if="remark" class="audit-banner">
    <div class="banner-header">
      <van-icon name="warning" class="banner-icon" />
      <span class="banner-title">审核未通过原因</span>
    </div>
    <div class="banner-content">
      {{ remark }}
    </div>
    <div class="banner-footer">
      请根据以上提示修改后再提交审核
    </div>
  </div>
</template>

<script setup>
defineProps({
  remark: {
    type: String,
    default: ''
  }
});
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.audit-banner {
  margin: 12px 16px;
  padding: 12px 16px;
  background: #fff1f0;
  border: 1px solid #ffa39e;
  border-radius: $border-radius-md;
  
  .banner-header {
    display: flex;
    align-items: center;
    gap: 6px;
    margin-bottom: 6px;
    
    .banner-icon {
      color: $danger-color;
      font-size: 16px;
    }
    
    .banner-title {
      color: #cf1322;
      font-size: 14px;
      font-weight: 600;
    }
  }
  
  .banner-content {
    color: #434343;
    font-size: 13px;
    line-height: 1.5;
    margin-bottom: 4px;
  }
  
  .banner-footer {
    color: $text-color-secondary;
    font-size: 12px;
  }
}
</style>
