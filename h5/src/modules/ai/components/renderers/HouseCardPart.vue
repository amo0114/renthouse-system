<script setup lang="ts">
/**
 * AI 对话模块 - 房源卡片渲染器
 */

import { computed, type PropType } from 'vue'
import { useRouter } from 'vue-router'
import type { HouseCardPart } from '../../domain/types'

const props = defineProps({
  part: {
    type: Object as PropType<HouseCardPart>,
    required: true
  }
})

const router = useRouter()

const data = computed(() => props.part.data)

function goDetail() {
  const id = data.value.houseId
  if (!id) return
  router.push(`/house/${id}`)
}
</script>

<template>
  <div class="house-card" @click="goDetail">
    <van-image
      class="card-thumb"
      width="56"
      height="56"
      radius="6"
      fit="cover"
      :src="data.coverUrl"
      error-icon="photo-o"
      loading-icon="photo-o"
    />
    <div class="card-main">
      <div class="house-title">{{ data.title || '房源推荐' }}</div>
      <div class="house-tags">
        <span v-if="data.district" class="tag">{{ data.district }}</span>
        <span v-if="data.roomType" class="tag">{{ data.roomType }}</span>
      </div>
    </div>
    <div class="card-price">
      <span class="price-num">{{ data.monthlyRent || '-' }}</span>
      <span class="price-unit">元/月</span>
    </div>
    <van-icon name="arrow" class="card-arrow" color="#999" size="14" />
  </div>
</template>

<style scoped lang="scss">
.house-card {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  padding: 12px;
  border-radius: 10px;
  background: var(--ai-primary-light, linear-gradient(135deg, #f0faf8, #f7fbfa));
  border: 1px solid var(--ai-primary, #d9efea);
  cursor: pointer;
  transition: all var(--ai-transition-fast, 0.15s);

  &:active {
    background: var(--ai-primary-light, #e4f5f1);
    transform: scale(0.98);
  }
}

.card-thumb {
  flex-shrink: 0;
}

.card-main {
  flex: 1;
  min-width: 0;
}

.house-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--ai-text, #1f2d3d);
  margin-bottom: 6px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.house-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.tag {
  display: inline-block;
  padding: 1px 8px;
  font-size: 11px;
  color: var(--ai-primary, #16a085);
  background: var(--ai-primary-light, #e8f8f5);
  border-radius: 4px;
  line-height: 1.6;
}

.card-price {
  flex-shrink: 0;
  text-align: right;
}

.price-num {
  font-size: 18px;
  font-weight: 700;
  color: var(--ai-error, #e74c3c);
}

.price-unit {
  display: block;
  font-size: 10px;
  color: var(--ai-text-tertiary, #999);
  margin-top: 2px;
}

.card-arrow {
  flex-shrink: 0;
}
</style>
