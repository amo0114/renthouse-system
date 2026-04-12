<template>
  <div class="nav-entries">
    <button
      type="button"
      class="nav-item"
      v-for="nav in list"
      :key="nav.id"
      @click="$emit('click', nav)"
    >
      <div class="nav-icon-wrap">
        <van-icon :name="nav.icon" size="24" color="#333" />
      </div>
      <span class="nav-name">{{ nav.name }}</span>
      <span v-if="nav.desc" class="nav-desc">{{ nav.desc }}</span>
    </button>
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
$primary: $primary-color;
$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;

.nav-entries {
  display: flex;
  justify-content: space-around;
  padding: 16px 0 20px;

  .nav-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    background: transparent;
    color: inherit;
    // 触控热区扩展至 44x44px
    min-width: 44px;
    min-height: 44px;
    padding: 8px 12px;
    border-radius: 12px;
    transition: background-color 0.2s;

    &:active {
      background-color: rgba($primary, 0.08);
    }

    .nav-icon-wrap {
      display: flex;
      align-items: center;
      justify-content: center;
      width: 44px;
      height: 44px;
      background: linear-gradient(135deg, rgba($primary, 0.1), rgba($primary, 0.05));
      border-radius: 12px;
      margin-bottom: 2px;
    }

    .nav-name {
      font-size: 13px;
      font-weight: 500;
      color: $text-1;
    }

    .nav-desc {
      font-size: 10px;
      color: $text-3;
      margin-top: -2px;
    }
  }
}
</style>
