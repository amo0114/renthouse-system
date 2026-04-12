<template>
  <div
    class="house-card"
    @click="$emit('click', house.id)"
  >
    <div class="card-cover">
      <van-image :src="house.coverImage" fit="cover" lazy-load />
      <span class="cover-tag" v-if="house.badge">{{ house.badge }}</span>
      <div class="cover-fav" @click.stop="$emit('favorite', house)">
        <van-icon
          :name="house.isFavorite ? 'like' : 'like-o'"
          :color="house.isFavorite ? '#ff4d4f' : '#fff'"
          :class="{ 'fav-animate': house.isFavorite }"
        />
      </div>
    </div>

    <div class="card-body">
      <h3 class="house-title">{{ house.title }}</h3>
      <p class="house-meta">
        <span class="meta-item">{{ house.roomType }}</span>
        <span class="meta-dot">·</span>
        <span class="meta-item">{{ house.area }}㎡</span>
        <span class="meta-dot">·</span>
        <span class="meta-item">{{ house.floor }}</span>
      </p>
      <p class="house-location">
        <van-icon name="location-o" size="11" />
        {{ house.district }}
        <span v-if="house.distance" class="distance-badge">
          {{ formatDistance(house.distance) }}
        </span>
      </p>
      <div class="card-footer">
        <div class="house-tags">
          <span v-for="tag in house.tags.slice(0, 3)" :key="tag" class="tag-item">
            {{ tag }}
          </span>
        </div>
        <div class="house-price">
          <span class="price-currency">¥</span>
          <span class="price-num">{{ house.monthlyRent }}</span>
          <span class="price-unit">/月</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  house: {
    type: Object,
    required: true
  }
})

defineEmits(['click', 'favorite'])

/**
 * 格式化距离显示
 * @param {number} km - 距离（公里）
 */
const formatDistance = (km) => {
  if (km == null) return ''
  if (km < 1) {
    return `${Math.round(km * 1000)}m`
  }
  return `${km.toFixed(1)}km`
}
</script>

<style lang="scss" scoped>
@use 'sass:color';

$primary: $primary-color;
$danger: $danger-color;
$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;
$bg-card: #fff;
$border: #eee;
$radius-lg: 14px;

.house-card {
  background: $bg-card;
  border-radius: $radius-lg;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  touch-action: manipulation;
  transition: transform 0.2s, box-shadow 0.2s;

  &:active {
    transform: scale(0.98);
    box-shadow: 0 1px 6px rgba(0, 0, 0, 0.1);
  }

  .card-cover {
    position: relative;
    height: 180px;

    :deep(.van-image) {
      width: 100%;
      height: 100%;
    }

    :deep(.van-image__img) {
      border-radius: $radius-lg $radius-lg 0 0;
    }

    .cover-tag {
      position: absolute;
      top: 0;
      left: 0;
      padding: 5px 12px;
      font-size: 11px;
      font-weight: 600;
      color: #fff;
      background: linear-gradient(135deg, $primary, #1abc9c);
      border-radius: $radius-lg 0 10px 0;
    }

    .cover-fav {
      position: absolute;
      top: 10px;
      right: 10px;
      // 触控热区扩展至 44x44px
      width: 44px;
      height: 44px;
      touch-action: manipulation;
      border-radius: 50%;
      background: rgba(0, 0, 0, 0.3);
      backdrop-filter: blur(4px);
      display: flex;
      align-items: center;
      justify-content: center;
      transition: all 0.2s;

      .van-icon {
        font-size: 16px;
        transition: transform 0.3s cubic-bezier(0.68, -0.55, 0.265, 1.55);
      }

      .fav-animate {
        animation: heartBeat 0.4s ease-in-out;
      }

      &:active {
        transform: scale(0.9);
      }
    }
  }

  .card-body {
    padding: 14px 16px 16px;

    .house-title {
      font-size: 16px;
      font-weight: 600;
      color: $text-1;
      line-height: 1.4;
      margin-bottom: 8px;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .house-meta {
      display: flex;
      align-items: center;
      font-size: 13px;
      color: $text-2;
      margin-bottom: 6px;

      .meta-item {
        color: $text-2;
      }

      .meta-dot {
        margin: 0 6px;
        color: #ddd;
      }
    }

    .house-location {
      display: flex;
      align-items: center;
      gap: 3px;
      font-size: 12px;
      color: $text-3;
      margin-bottom: 12px;

      .distance-badge {
        margin-left: 6px;
        padding: 1px 6px;
        font-size: 10px;
        color: #1890ff;
        background: rgba(24, 144, 255, 0.1);
        border-radius: 8px;
      }
    }

    .card-footer {
      display: flex;
      align-items: flex-end;
      justify-content: space-between;
    }

    .house-tags {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;

      .tag-item {
        padding: 3px 8px;
        font-size: 10px;
        color: $primary;
        background: rgba($primary, 0.1);
        border-radius: 3px;
        border: 0.5px solid rgba($primary, 0.2);
      }
    }

    .house-price {
      display: flex;
      align-items: baseline;

      .price-currency {
        font-size: 13px;
        font-weight: 600;
        color: $danger;
      }

      .price-num {
        font-size: 22px;
        font-weight: 700;
        color: $danger;
        margin-left: 1px;
      }

      .price-unit {
        font-size: 11px;
        color: $text-3;
        margin-left: 2px;
      }
    }
  }
}

@keyframes heartBeat {
  0% { transform: scale(1); }
  25% { transform: scale(1.3); }
  50% { transform: scale(1); }
  75% { transform: scale(1.2); }
  100% { transform: scale(1); }
}
</style>
