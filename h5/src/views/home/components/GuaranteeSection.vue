<template>
  <div class="guarantee-section">
    <div class="guarantee-item" v-for="item in guaranteeItems" :key="item.label">
      <div class="guarantee-icon">
        <van-icon :name="item.icon" size="18" :color="primaryColor" />
      </div>
      <div class="guarantee-content">
        <span class="guarantee-label">{{ item.label }}</span>
        <span class="guarantee-desc">{{ item.desc }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'

const primaryColor = '#16a085'

const guaranteeItems = ref([
  {
    icon: 'shield-o',
    label: '真实房源',
    desc: '实地认证'
  },
  {
    icon: 'paid',
    label: '资金托管',
    desc: '安全交易'
  },
  {
    icon: 'description',
    label: '签约保障',
    desc: '电子合同'
  },
  {
    icon: 'service-o',
    label: '售后支持',
    desc: '专属客服'
  }
])
</script>

<style lang="scss" scoped>
$primary: $primary-color;
$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;
$bg-card: #fff;

.guarantee-section {
  display: flex;
  justify-content: space-between;
  padding: 14px 8px;
  background: $bg-card;
  border-radius: 12px;
  margin-bottom: 12px;

  .guarantee-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    flex: 1;
    text-align: center;

    .guarantee-icon {
      display: flex;
      align-items: center;
      justify-content: center;
      width: 36px;
      height: 36px;
      background: rgba($primary, 0.08);
      border-radius: 10px;
      margin: 0 auto;
    }

    .guarantee-content {
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .guarantee-label {
      font-size: 12px;
      font-weight: 600;
      color: $text-1;
      line-height: 1.2;
    }

    .guarantee-desc {
      font-size: 10px;
      color: $text-3;
      line-height: 1.2;
    }
  }
}
</style>
