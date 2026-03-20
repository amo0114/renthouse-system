<template>
  <div class="nav-entries">
    <div
      class="nav-item"
      v-for="nav in list"
      :key="nav.id"
      @click="$emit('click', nav)"
    >
      <van-icon :name="nav.icon" size="24" color="#333" />
      <span>{{ nav.name }}</span>
    </div>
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
$text-2: #666;

.nav-entries {
  display: flex;
  justify-content: space-around;
  padding: 16px 0 20px;

  .nav-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;

    span {
      font-size: 12px;
      color: $text-2;
    }

    &:active {
      opacity: 0.7;
    }
  }
}
</style>
