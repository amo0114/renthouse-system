<template>
  <section class="section">
    <div class="section-header">
      <h2 class="section-title">
        <i class="title-dot"></i>
        热门商圈
      </h2>
      <button type="button" class="section-more" @click="$emit('more')">
        更多 <van-icon name="arrow" size="11" />
      </button>
    </div>

    <div class="area-list">
      <button
        type="button"
        class="area-item"
        v-for="area in list"
        :key="area.id"
        @click="$emit('click', area)"
      >
        <span class="area-name">{{ area.name }}</span>
        <span class="area-count">{{ area.count }}套</span>
      </button>
    </div>
  </section>
</template>

<script setup>
defineProps({
  list: {
    type: Array,
    default: () => []
  }
})

defineEmits(['click', 'more'])
</script>

<style lang="scss" scoped>
$primary: $primary-color;
$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;
$bg-card: #fff;
$bg-muted: #f5f5f5;
$border: #eee;
$radius-sm: 6px;

.section {
  margin-bottom: 28px;

  .section-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 14px;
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

  .section-more {
    display: flex;
    align-items: center;
    gap: 2px;
    font-size: 12px;
    color: $text-3;
    background: transparent;

    &:active {
      opacity: 0.7;
    }
  }
}

.area-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;

  .area-item {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px 14px;
    background: $bg-card;
    border-radius: $radius-sm;
    border: 1px solid $border;
    text-align: left;
    transition: background 0.15s;

    .area-name {
      font-size: 13px;
      font-weight: 500;
      color: $text-1;
    }

    .area-count {
      font-size: 11px;
      color: $text-3;
    }

    &:active {
      background: $bg-muted;
    }
  }
}
</style>
