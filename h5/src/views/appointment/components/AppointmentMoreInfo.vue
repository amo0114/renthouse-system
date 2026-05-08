<template>
  <div class="appointment-info-section">
    <!-- 取消原因 (仅在取消状态显示) -->
    <van-cell-group inset class="info-group" v-if="detail.status === 2 && detail.cancelReason">
      <van-cell>
        <template #title>
          <div class="cancel-reason-title">
            <van-icon name="warning-o" color="#ee0a24" />
            <span>取消原因</span>
          </div>
          <div class="cancel-reason-text">{{ detail.cancelReason }}</div>
        </template>
      </van-cell>
    </van-cell-group>

    <!-- 联系人与备注信息 -->
    <van-cell-group inset class="info-group">
      <van-cell title="联系人" :value="detail.contactName" />
      <van-cell title="联系电话" is-link>
        <template #value>
          <a :href="`tel:${detail.contactPhone}`" class="phone-link" @click.stop>
            {{ detail.contactPhone }}
            <van-icon name="phone-circle" size="18" class="phone-icon" />
          </a>
        </template>
      </van-cell>
      <van-cell title="留言备注" :label="detail.message || '无'" />
    </van-cell-group>

    <!-- 订单基础信息 -->
    <van-cell-group inset class="info-group order-meta">
      <van-cell title="预约编号" :value="detail.appointNo" />
      <van-cell title="创建时间" :value="formatDateTime(detail.createTime)" />
    </van-cell-group>
  </div>
</template>

<script setup>
import { formatDateTime } from '@/utils/format';

const props = defineProps({
  detail: {
    type: Object,
    required: true
  }
});
</script>

<style lang="scss" scoped>
@import '@/styles/variables.scss';

.appointment-info-section {
  margin-top: 12px;
}

.info-group {
  margin-bottom: 12px;
  
  :deep(.van-cell) {
    background: $background-color-light;
  }
}

.cancel-reason-title {
  display: flex;
  align-items: center;
  gap: 6px;
  color: $danger-color;
  font-weight: bold;
  font-size: 14px;
  margin-bottom: 6px;
}

.cancel-reason-text {
  font-size: 14px;
  color: $text-color;
  line-height: 1.5;
}

.phone-link {
  color: $primary-color;
  text-decoration: none;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-weight: bold;
  
  .phone-icon {
    vertical-align: middle;
  }
}

.order-meta {
  :deep(.van-cell__title), :deep(.van-cell__value) {
    font-size: 12px;
    color: $text-color-secondary;
  }
}
</style>
