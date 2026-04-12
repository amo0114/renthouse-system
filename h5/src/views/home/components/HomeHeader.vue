<template>
  <header class="header">
    <button type="button" class="header-left" @click="$emit('selectCity')">
      <van-icon name="location-o" size="15" />
      <span class="city">{{ currentCity }}</span>
      <van-icon name="arrow-down" size="10" />
    </button>
    <div class="header-title">
      <span class="brand-icon">
        <van-icon name="home-o" size="14" />
        <van-icon name="like" size="8" class="heart-icon" />
      </span>
      <span class="brand-text">此心安处</span>
    </div>
    <button type="button" class="header-right" @click="$emit('goMessage')">
      <van-icon name="bell-o" size="20">
        <van-badge v-if="unreadCount > 0" :content="unreadCount" :offset="[-2, 2]" />
      </van-icon>
    </button>
  </header>
</template>

<script setup>
defineProps({
  currentCity: {
    type: String,
    default: ''
  },
  unreadCount: {
    type: Number,
    default: 0
  }
})

defineEmits(['selectCity', 'goMessage'])
</script>

<style lang="scss" scoped>
@use 'sass:color';

$primary: $primary-color;
$text-1: #1a1a1a;
$bg-card: #fff;
$border: #eee;

.header {
  position: sticky;
  top: 0;
  z-index: 100;
  display: flex;
  align-items: center;
  justify-content: space-between;
  // 顶部安全区适配（刘海屏/PWA）
  padding-top: constant(safe-area-inset-top);
  padding-top: env(safe-area-inset-top);
  height: calc(50px + constant(safe-area-inset-top));
  height: calc(50px + env(safe-area-inset-top));
  padding-left: 16px;
  padding-right: 16px;
  padding-bottom: 0;
  background: $bg-card;
  border-bottom: 1px solid $border;

  .header-left {
    min-width: 0;
    max-width: calc(50% - 84px);
    display: flex;
    align-items: center;
    gap: 3px;
    font-size: 14px;
    color: $text-1;
    overflow: hidden;
    background: transparent;
    text-align: left;

    .city {
      display: inline-block;
      min-width: 0;
      max-width: 100%;
      font-weight: 600;
      margin: 0 2px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }

  .header-title {
    position: absolute;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    align-items: center;
    gap: 6px;
    max-width: 120px;
    pointer-events: none;

    .brand-icon {
      position: relative;
      display: flex;
      align-items: center;
      color: $primary;

      .heart-icon {
        position: absolute;
        top: -4px;
        right: -6px;
        color: #ff6b6b;
      }
    }

    .brand-text {
      font-family: 'LXGW WenKai', 'PingFang SC', serif;
      font-size: 17px;
      font-weight: 600;
      background: linear-gradient(135deg, $primary, #1abc9c);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
      background-clip: text;
      letter-spacing: 2px;
    }
  }

  .header-right {
    flex: 0 0 auto;
    padding: 6px;
    background: transparent;
    color: $text-1;
    // 触控热区扩展至 44x44px
    @include tap-target(44px);
  }
}
</style>
