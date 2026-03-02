<template>
  <div class="house-card" @click="goDetail">
    <van-image
      class="card-thumb"
      width="56"
      height="56"
      radius="6"
      fit="cover"
      :src="data.coverUrl"
      :error-icon="'photo-o'"
      :loading-icon="'photo-o'"
    />
    <div class="card-main">
      <div class="house-title">{{ data.title || '房源推荐' }}</div>
      <div class="house-tags">
        <span class="tag" v-if="data.district">{{ data.district }}</span>
        <span class="tag" v-if="data.roomType">{{ data.roomType }}</span>
      </div>
    </div>
    <div class="card-price">
      <span class="price-num">{{ data.monthlyRent || '-' }}</span>
      <span class="price-unit">元/月</span>
    </div>
    <van-icon name="arrow" class="card-arrow" color="#999" size="14" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  part: {
    type: Object,
    required: true
  }
})

const router = useRouter()
const data = computed(() => props.part?.data || {})

const goDetail = () => {
  const id = data.value.houseId
  if (!id) return
  router.push(`/house/${id}`)
}
</script>

<style scoped lang="scss">
.house-card {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  padding: 12px;
  border-radius: 10px;
  background: linear-gradient(135deg, #f0faf8, #f7fbfa);
  border: 1px solid #d9efea;
  cursor: pointer;
  transition: all 0.2s;

  &:active {
    background: #e4f5f1;
    transform: scale(0.98);
  }
}

.card-thumb {
  flex-shrink: 0;
}

.card-main {
  flex: 1;
  min-width: 0;
}

.house-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
  margin-bottom: 6px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.house-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.tag {
  display: inline-block;
  padding: 1px 8px;
  font-size: 11px;
  color: #16a085;
  background: #e8f8f5;
  border-radius: 4px;
  line-height: 1.6;
}

.card-price {
  flex-shrink: 0;
  text-align: right;
}

.price-num {
  font-size: 18px;
  font-weight: 700;
  color: #e74c3c;
}

.price-unit {
  display: block;
  font-size: 10px;
  color: #999;
  margin-top: 2px;
}

.card-arrow {
  flex-shrink: 0;
}
</style>
