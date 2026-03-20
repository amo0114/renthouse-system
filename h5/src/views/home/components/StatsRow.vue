<template>
  <div class="stats-row">
    <div class="stat" v-for="stat in stats" :key="stat.label">
      <span class="stat-value">{{ stat.value }}</span>
      <span class="stat-label">{{ stat.label }}</span>
    </div>
  </div>
</template>

<script setup>
defineProps({
  stats: {
    type: Array,
    default: () => []
  }
})
</script>

<style lang="scss" scoped>
$primary: $primary-color;
$text-3: #999;

.stats-row {
  display: flex;
  justify-content: space-around;
  padding: 10px 0 16px;

  .stat {
    text-align: center;

    .stat-value {
      display: block;
      font-size: 15px;
      font-weight: 700;
      color: $primary;
    }

    .stat-label {
      font-size: 11px;
      color: $text-3;
    }
  }
}
</style>
