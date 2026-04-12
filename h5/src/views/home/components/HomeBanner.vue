<template>
  <div class="banner" v-if="list.length">
    <van-swipe :autoplay="5000" :show-indicators="list.length > 1">
      <van-swipe-item v-for="item in list" :key="item.id">
        <button type="button" class="banner-card" @click="$emit('click', item)">
          <div class="banner-text">
            <span class="banner-tag">{{ item.tag }}</span>
            <p class="banner-title">{{ item.title }}</p>
            <p class="banner-desc">{{ item.desc }}</p>
          </div>
          <van-icon name="arrow" class="banner-arrow" />
        </button>
      </van-swipe-item>
    </van-swipe>
  </div>
</template>

<script setup>
defineProps({
  list: {
    type: Array,
    default: () => []
  }
})

defineEmits(['click'])
</script>

<style lang="scss" scoped>
@use 'sass:color';

$primary: $primary-color;
$primary-light: $primary-color-bg;
$primary-medium: color.adjust($primary-color, $lightness: 15%);
$text-1: #1a1a1a;
$text-2: #666;
$bg-card: #fff;
$radius-md: 10px;

.banner {
  margin-bottom: 20px;

  :deep(.van-swipe__indicator) {
    background: rgba(0, 0, 0, 0.15);
  }

  :deep(.van-swipe__indicator--active) {
    background: $primary;
  }

  .banner-card {
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 16px 18px;
    border: 0;
    background: linear-gradient(135deg, $primary-light 0%, $primary-medium 100%);
    border-radius: $radius-md;
    text-align: left;
  }

  .banner-text {
    .banner-tag {
      display: inline-block;
      padding: 2px 6px;
      font-size: 10px;
      color: $bg-card;
      background: $primary;
      border-radius: 3px;
      margin-bottom: 6px;
    }

    .banner-title {
      font-size: 16px;
      font-weight: 600;
      color: $text-1;
      margin-bottom: 4px;
    }

    .banner-desc {
      font-size: 12px;
      color: $text-2;
    }
  }

  .banner-arrow {
    color: $primary;
    font-size: 14px;
  }
}
</style>
