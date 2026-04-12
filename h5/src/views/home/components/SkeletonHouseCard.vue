<template>
  <div class="skeleton-house-card">
    <div class="skeleton-cover"></div>
    <div class="skeleton-body">
      <div class="skeleton-title"></div>
      <div class="skeleton-meta"></div>
      <div class="skeleton-location"></div>
      <div class="skeleton-footer">
        <div class="skeleton-tags">
          <span class="skeleton-tag"></span>
          <span class="skeleton-tag"></span>
        </div>
        <div class="skeleton-price"></div>
      </div>
    </div>
  </div>
</template>

<script setup>
</script>

<style lang="scss" scoped>
$bg-skeleton: #f0f0f0;
$bg-shimmer: #e8e8e8;

@keyframes shimmer {
  0% {
    background-position: -200% 0;
  }
  100% {
    background-position: 200% 0;
  }
}

@mixin skeleton-base {
  background: linear-gradient(90deg, $bg-skeleton 25%, $bg-shimmer 50%, $bg-skeleton 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite linear;
  border-radius: 4px;
}

.skeleton-house-card {
  background: #fff;
  border-radius: 14px;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);

  .skeleton-cover {
    height: 180px;
    @include skeleton-base;
    border-radius: 14px 14px 0 0;
  }

  .skeleton-body {
    padding: 14px 16px 16px;

    .skeleton-title {
      width: 70%;
      height: 20px;
      @include skeleton-base;
      margin-bottom: 10px;
    }

    .skeleton-meta {
      width: 50%;
      height: 14px;
      @include skeleton-base;
      margin-bottom: 8px;
    }

    .skeleton-location {
      width: 35%;
      height: 12px;
      @include skeleton-base;
      margin-bottom: 14px;
    }

    .skeleton-footer {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;

      .skeleton-tags {
        display: flex;
        gap: 8px;

        .skeleton-tag {
          width: 40px;
          height: 18px;
          @include skeleton-base;
        }
      }

      .skeleton-price {
        width: 70px;
        height: 24px;
        @include skeleton-base;
      }
    }
  }
}
</style>
