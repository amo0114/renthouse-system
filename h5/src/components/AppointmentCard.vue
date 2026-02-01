<template>
  <div class="appointment-card" @click="emit('click')">
    <div class="card-header">
      <slot name="header" />
    </div>
    <div class="card-body">
      <slot name="body" />
    </div>
    <div v-if="$slots.footer" class="card-footer">
      <slot name="footer" />
    </div>
  </div>
</template>

<script setup>
const emit = defineEmits(['click'])
</script>

<style lang="scss" scoped>
.appointment-card {
  background: #fff;
  margin: 12px;
  padding: 16px;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.02);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.card-body {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.card-footer {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #f9f9f9;
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
</style>
