<template>
  <section class="section section-guide">
    <div class="section-header">
      <h2 class="section-title">
        <i class="title-dot"></i>
        租房须知
      </h2>
    </div>
    <div class="guide-list">
      <button
        type="button"
        class="guide-item"
        v-for="g in list"
        :key="g.id"
        @click="$emit('click', g.id)"
      >
        <span class="guide-title">{{ g.title }}</span>
        <van-icon name="arrow" size="12" color="#ccc" />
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

defineEmits(['click'])
</script>

<style lang="scss" scoped>
$primary: $primary-color;
$text-2: #666;
$text-3: #999;
$bg-card: #fff;
$bg-muted: #f5f5f5;
$border: #eee;
$radius-md: 10px;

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
    color: $text-2;

    .title-dot {
      width: 4px;
      height: 16px;
      background: $primary;
      border-radius: 2px;
    }
  }
}

.guide-list {
  background: $bg-card;
  border-radius: $radius-md;
  border: 1px solid $border;
}

.guide-item {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  background: transparent;
  text-align: left;
  transition: background 0.15s;

  &:not(:last-child) {
    border-bottom: 1px solid $border;
  }

  .guide-title {
    font-size: 13px;
    color: $text-2;
  }

  &:active {
    background: $bg-muted;
  }
}
</style>
