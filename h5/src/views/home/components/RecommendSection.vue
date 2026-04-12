<template>
  <section class="section recommend-section" v-if="list.length > 0">
    <div class="section-header">
      <div class="title-group">
        <h2 class="section-title">
          <i class="title-dot"></i>
          {{ title }}
        </h2>
        <p class="section-desc">{{ description }}</p>
      </div>
      <button type="button" class="section-more" @click="$emit('more')">
        更多 <van-icon name="arrow" size="11" />
      </button>
    </div>

    <div class="recommend-scroll">
      <button
        type="button"
        class="recommend-card"
        v-for="house in list"
        :key="house.id"
        @click="$emit('click', house.id)"
      >
        <div class="recommend-cover">
          <van-image :src="house.coverImage" fit="cover" lazy-load />
        </div>
        <div class="recommend-info">
          <p class="recommend-title">{{ house.title }}</p>
          <p class="recommend-meta">{{ house.roomType }} · {{ house.area }}㎡</p>
          <p class="recommend-price">
            <span class="price-num">¥{{ house.monthlyRent }}</span>
            <span class="price-unit">/月</span>
          </p>
        </div>
      </button>
    </div>
  </section>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  title: {
    type: String,
    default: '推荐'
  },
  list: {
    type: Array,
    default: () => []
  }
})

defineEmits(['click', 'more'])

// 根据标题生成解释性文案
const description = computed(() => {
  if (props.title === '最近浏览') {
    return '您最近浏览过的房源'
  }
  if (props.title === '猜你喜欢') {
    return '为您挑选当前热门好房'
  }
  return '根据您的偏好精选推荐'
})
</script>

<style lang="scss" scoped>
$primary: $primary-color;
$danger: $danger-color;
$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;
$bg-card: #fff;
$radius-md: 10px;

.section {
  margin-bottom: 28px;

  .section-header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    margin-bottom: 14px;
  }

  .title-group {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }

  .section-title {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 17px;
    font-weight: 700;
    color: $text-1;

    .title-dot {
      width: 4px;
      height: 16px;
      background: $primary;
      border-radius: 2px;
    }
  }

  .section-desc {
    font-size: 12px;
    color: $text-3;
    margin-left: 12px;
  }

  .section-more {
    display: flex;
    align-items: center;
    gap: 2px;
    font-size: 12px;
    color: $text-3;
    background: transparent;
    padding: 4px 0;

    &:active {
      opacity: 0.7;
    }
  }
}

.recommend-scroll {
  display: flex;
  gap: 12px;
  overflow-x: auto;
  padding-bottom: 4px;
  -webkit-overflow-scrolling: touch;

  &::-webkit-scrollbar {
    display: none;
  }
}

.recommend-card {
  flex-shrink: 0;
  width: 140px;
  background: $bg-card;
  border-radius: $radius-md;
  border: 0;
  overflow: hidden;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  text-align: left;
  transition: transform 0.2s;

  &:active {
    transform: scale(0.97);
  }

  .recommend-cover {
    width: 100%;
    height: 100px;

    :deep(.van-image) {
      width: 100%;
      height: 100%;
    }
  }

  .recommend-info {
    padding: 10px;

    .recommend-title {
      font-size: 13px;
      font-weight: 500;
      color: $text-1;
      line-height: 1.3;
      margin-bottom: 4px;
      display: -webkit-box;
      -webkit-line-clamp: 1;
      line-clamp: 1;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .recommend-meta {
      font-size: 11px;
      color: $text-3;
      margin-bottom: 6px;
    }

    .recommend-price {
      .price-num {
        font-size: 15px;
        font-weight: 700;
        color: $danger;
      }

      .price-unit {
        font-size: 10px;
        color: $text-3;
      }
    }
  }
}
</style>
