<script setup lang="ts">
/**
 * AI 对话模块 - 房源卡片渲染器 (Showcase Redesign)
 */

import { computed, type PropType } from 'vue'
import { useRouter } from 'vue-router'
import type { Segment } from '../../domain/types'

type CardSegment = Extract<Segment, { kind: 'card' }>

const props = defineProps({
  segment: {
    type: Object as PropType<CardSegment>,
    required: true
  }
})

const router = useRouter()
const data = computed(() => props.segment.data)
const hasCover = computed(() => Boolean(data.value.coverUrl))
const displayRent = computed(() => {
  const rent = data.value.monthlyRent
  if (rent === null || rent === undefined || rent === '') {
    return '--'
  }

  const numericRent = Number(rent)
  return Number.isFinite(numericRent) ? numericRent.toLocaleString('zh-CN') : String(rent)
})
const displayArea = computed(() => {
  const area = data.value.area
  if (area === null || area === undefined || area === '') {
    return ''
  }

  const numericArea = Number(area)
  return Number.isFinite(numericArea) ? String(numericArea) : String(area)
})
const metaItems = computed(() => {
  const items: string[] = []

  if (data.value.district) {
    items.push(String(data.value.district))
  }

  if (data.value.roomType) {
    items.push(String(data.value.roomType))
  }

  if (displayArea.value) {
    items.push(`${displayArea.value}m²`)
  }

  return items
})

function goDetail() {
  const id = data.value.houseId
  if (!id) return
  router.push(`/house/${id}`)
}
</script>

<template>
  <div class="concierge-property-showcase" @click="goDetail">
    <div class="showcase-cover">
      <van-image
        v-if="hasCover"
        width="100%"
        height="180"
        fit="cover"
        :src="data.coverUrl"
        class="cover-img"
      />
      <div v-else class="cover-placeholder">
        <van-icon name="home-o" size="22" />
        <span>房源图片待补充</span>
      </div>
      <div class="price-badge">
        <span class="currency">¥</span>
        <span class="amount">{{ displayRent }}</span>
        <span class="period">/月</span>
      </div>
    </div>
    
    <div class="showcase-info">
      <h4 class="property-title">{{ data.title || '精选房源推荐' }}</h4>
      <div class="property-meta">
        <template v-for="(item, index) in metaItems" :key="`${item}-${index}`">
          <span v-if="index > 0" class="meta-sep">|</span>
          <span class="meta-item">{{ item }}</span>
        </template>
      </div>
      
      <div class="showcase-footer">
        <span class="view-details">查看房源详情</span>
        <van-icon name="arrow" class="footer-arrow" />
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.concierge-property-showcase {
  margin: 0;
  background: var(--ai-surface);
  border: 1px solid var(--ai-border-subtle);
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.04);
  transition: transform 0.2s var(--ai-easing);

  &:active {
    transform: scale(0.98);
  }
}

.showcase-cover {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 10;
  max-height: 160px;
  overflow: hidden;
  background: #f8f9fa;
}

.cover-img {
  height: 100%;
}

.cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--ai-text-tertiary);
  font-size: 11px;
}

.price-badge {
  position: absolute;
  bottom: 10px;
  right: 10px;
  background: var(--ai-primary);
  color: #fff;
  padding: 4px 10px;
  border-radius: 6px;
  display: flex;
  align-items: baseline;
  gap: 1px;

  .currency { font-size: 10px; }
  .amount { font-size: 16px; font-weight: 700; }
  .period { font-size: 10px; opacity: 0.9; }
}

.showcase-info {
  padding: 12px 14px;
}

.property-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--ai-text);
  margin: 0 0 6px 0;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.property-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--ai-text-tertiary);
  margin-bottom: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.meta-sep { opacity: 0.4; }

.showcase-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  border-top: 1px solid #f1f3f5;
  
  .view-details {
    font-size: 11px;
    font-weight: 600;
    color: var(--ai-primary);
  }
  
  .footer-arrow {
    font-size: 12px;
    color: var(--ai-primary);
  }
}
</style>
