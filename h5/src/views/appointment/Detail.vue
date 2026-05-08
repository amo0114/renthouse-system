<template>
  <div class="appointment-detail-page">
    <van-nav-bar title="预约详情" left-arrow @click-left="$router.back()" fixed placeholder />
    
    <div class="content" v-if="detail">
      <!-- 状态栏 -->
      <div class="status-section">
        <div class="status-left">
          <div class="status-icon" :class="statusClass">
             <van-icon :name="statusIconName" />
          </div>
        </div>
        <div class="status-content">
          <div class="status-text">{{ statusText }}</div>
          <div class="status-desc">{{ statusDesc }}</div>
        </div>
      </div>
      
      <!-- 核心信息：时间 -->
      <van-cell-group inset class="info-group">
        <van-cell title="看房时间" icon="clock-o" />
        <div class="time-block">
          <div class="date">{{ formatDate(detail.appointDate, 'M月D日 dddd') }}</div>
          <div class="time">{{ detail.appointStart }} — {{ detail.appointEnd }}</div>
        </div>
      </van-cell-group>
      
      <!-- 核心信息：房源 -->
      <van-cell-group inset class="info-group">
        <van-cell title="意向房源" icon="wap-home-o" is-link @click="navigateToHouse" />
        <div class="house-block" @click="navigateToHouse">
          <van-image
            width="80"
            height="60"
            :src="detail.houseImage || ''"
            radius="4"
            fit="cover"
            class="house-cover-image"
          >
            <template #error>
              <div class="image-placeholder">
                <van-icon name="photo-o" size="20" />
              </div>
            </template>
          </van-image>
          <div class="house-info">
            <div class="title">{{ detail.houseTitle }}</div>
            <div class="address">{{ detail.houseAddress }}</div>
            <div class="price">
              <span class="amount">{{ detail.housePrice }}</span>
              <span class="unit">/月</span>
            </div>
          </div>
        </div>
      </van-cell-group>
      
      <!-- 联系人与备注信息 -->
      <AppointmentMoreInfo :detail="detail" />
    </div>
    
    <!-- Action Bar -->
    <div class="action-bar" v-if="showActions">
      <!-- 租客视角 -->
      <template v-if="isTenant">
        <!-- 待确认：可取消 -->
        <van-button
          v-if="detail.status === 0"
          type="default"
          block
          round
          @click="handleCancel"
        >
          取消预约
        </van-button>
        <!-- 已确认：预约开始前2小时可取消 -->
        <van-button
          v-if="detail.status === 1 && canTenantCancel"
          type="default"
          block
          round
          @click="handleCancel"
        >
          取消预约
        </van-button>
        <!-- 已完成：可申请签约 -->
        <van-button
          v-if="detail.status === 3"
          type="primary"
          block
          round
          @click="handleApplyAgreement"
        >
          申请签约
        </van-button>
      </template>

      <!-- 房东视角 -->
      <template v-if="isLandlord">
        <!-- 待确认：可拒绝/确认 -->
        <div class="btn-group" v-if="detail.status === 0">
          <van-button type="danger" plain block round @click="handleLandlordCancel">
            拒绝
          </van-button>
          <van-button type="primary" block round @click="handleConfirm">
            确认预约
          </van-button>
        </div>
        <!-- 已确认：可标记完成/取消 -->
        <div class="btn-group" v-if="detail.status === 1">
          <van-button type="default" block round @click="handleLandlordCancel">
            取消预约
          </van-button>
          <van-button type="primary" block round @click="handleComplete">
            确认看房完成
          </van-button>
        </div>
      </template>
    </div>
    
    <!-- Cancel Dialog -->
    <van-dialog 
      v-model:show="showCancelDialog" 
      title="取消预约" 
      show-cancel-button 
      :before-close="beforeCancelDialogClose"
      confirm-button-text="确认取消"
      class-name="cancel-dialog"
    >
      <div class="dialog-content">
        <div class="reason-tags">
           <div 
             v-for="tag in cancelTags" 
             :key="tag"
             class="reason-tag"
             :class="{ active: cancelReason === tag }"
             @click="selectReason(tag)"
           >
             {{ tag }}
           </div>
        </div>
        <van-field
          v-model="cancelReason"
          rows="3"
          autosize
          type="textarea"
          maxlength="200"
          show-word-limit
          placeholder="请输入或选择取消原因"
          class="reason-input"
        />
      </div>
    </van-dialog>

    <!-- Confirm Dialog -->
    <van-dialog
      v-model:show="showConfirmDialog"
      title="确认预约"
      message="确定接受该看房预约吗？"
      message-align="center"
      show-cancel-button
      :before-close="beforeConfirmDialogClose"
      confirm-button-text="确认接受"
      :confirm-button-disabled="confirming"
    />

    <!-- Complete Dialog -->
    <van-dialog
      v-model:show="showCompleteDialog"
      title="确认看房完成"
      message="确认租客已完成看房吗？"
      message-align="center"
      show-cancel-button
      :before-close="beforeCompleteDialogClose"
      confirm-button-text="确认完成"
      :confirm-button-disabled="confirming"
    />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { showToast, showLoadingToast, closeToast } from 'vant';
import { useUserStore } from '@/stores/user';
import dayjs from 'dayjs';
import 'dayjs/locale/zh-cn';
import AppointmentMoreInfo from './components/AppointmentMoreInfo.vue';
import { appointmentStatusMap, getStatusIconName, getStatusDesc } from '@/utils/appointment';
import { formatDate } from '@/utils/format';
import { useAppointmentDetail } from '@/usecases/appointment/useAppointmentDetail';

dayjs.locale('zh-cn');

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();

const detail = ref(null);
const showCancelDialog = ref(false);
const showConfirmDialog = ref(false);
const showCompleteDialog = ref(false);
const cancelReason = ref('');
const isLandlordAction = ref(false);
const confirming = ref(false);

const { fetchAppointmentDetail, confirm, cancel, landlordCancel, complete } = useAppointmentDetail();

const cancelTags = [
  '行程有变',
  '已找到其他房源',
  '距离太远',
  '联系不上房东',
  '信息不符'
];

const selectReason = (tag) => {
  cancelReason.value = tag;
};

const isTenant = computed(() => detail.value && String(userStore.userId) === String(detail.value.userId));
const isLandlord = computed(() => detail.value && String(userStore.userId) === String(detail.value.landlordId));

const statusText = computed(() => detail.value ? appointmentStatusMap[detail.value.status]?.text : '');
const statusDesc = computed(() => detail.value ? getStatusDesc(detail.value.status, isTenant.value) : '');
const statusClass = computed(() => detail.value ? appointmentStatusMap[detail.value.status]?.class : '');

const statusIconName = computed(() => {
    if (!detail.value) return '';
    return getStatusIconName(detail.value.status);
});

const showActions = computed(() => {
  if (!detail.value) return false;
  // 租客：待确认可取消，已确认且预约前2小时可取消，已完成可申请签约
  if (isTenant.value) {
    if (detail.value.status === 0) return true;
    if (detail.value.status === 1 && canTenantCancel.value) return true;
    if (detail.value.status === 3) return true;
  }
  // 房东：待确认可拒绝/确认，已确认可取消/完成
  if (isLandlord.value && [0, 1].includes(detail.value.status)) return true;
  return false;
});

/**
 * 租客是否可取消（已确认状态下，预约开始前2小时可取消）
 */
const canTenantCancel = computed(() => {
  if (!detail.value || detail.value.status !== 1) return false;
  // 解析预约开始时间
  const dateStr = detail.value.appointDate;
  const timeStr = detail.value.appointStart;
  if (!dateStr || !timeStr) return false;
  const appointStart = dayjs(`${dateStr} ${timeStr}`);
  const limitTime = appointStart.subtract(2, 'hour');
  return dayjs().isBefore(limitTime);
});


const fetchDetail = async () => {
  const toast = showLoadingToast({ forbidClick: true, duration: 0 });
  try {
    detail.value = await fetchAppointmentDetail(route.params.id);
  } catch (error) {
    showToast('加载失败');
    console.error(error);
  } finally {
    closeToast();
  }
};

const navigateToHouse = () => {
  router.push(`/house/${detail.value.houseId}`);
};

const handleApplyAgreement = () => {
  if (!detail.value?.houseId) {
    showToast('房源信息缺失');
    return;
  }
  router.push(`/agreement/create/${detail.value.houseId}`);
};

const handleCancel = () => {
  isLandlordAction.value = false;
  cancelReason.value = '';
  showCancelDialog.value = true;
};

const handleLandlordCancel = () => {
  isLandlordAction.value = true;
  cancelReason.value = '';
  showCancelDialog.value = true;
};

const beforeCancelDialogClose = (action) => new Promise(async (resolve) => {
  if (action === 'confirm') {
    if (!cancelReason.value?.trim()) {
      showToast('请输入取消原因');
      resolve(false);
      return;
    }
    const success = await confirmCancel();
    resolve(success);
  } else {
    resolve(true); // Allow cancel to close
  }
});

const confirmCancel = async () => {
    const toast = showLoadingToast({ forbidClick: true, duration: 0 });
    try {
      if (isLandlordAction.value) {
        await landlordCancel(detail.value.id, { reason: cancelReason.value });
      } else {
        await cancel(detail.value.id, { reason: cancelReason.value });
      }
      showToast('取消成功');
      await fetchDetail();
      return true;
  } catch (error) {
    showToast('操作失败');
    console.error(error);
    return false;
  } finally {
    closeToast();
  }
};

const handleConfirm = () => {
  showConfirmDialog.value = true;
};

const beforeConfirmDialogClose = (action) => new Promise(async (resolve) => {
  if (action !== 'confirm') {
    resolve(true);
    return;
  }
  if (confirming.value) {
    resolve(false);
    return;
  }

  confirming.value = true;
  const toast = showLoadingToast({ forbidClick: true, duration: 0 });
  try {
    await confirm(detail.value.id);
    showToast('确认成功');
    await fetchDetail();
    resolve(true);
  } catch (error) {
    showToast('操作失败');
    console.error(error);
    resolve(false);
  } finally {
    confirming.value = false;
    closeToast();
  }
});

const handleComplete = () => {
  showCompleteDialog.value = true;
};

const beforeCompleteDialogClose = (action) => new Promise(async (resolve) => {
  if (action !== 'confirm') {
    resolve(true);
    return;
  }
  if (confirming.value) {
    resolve(false);
    return;
  }

  confirming.value = true;
  const toast = showLoadingToast({ forbidClick: true, duration: 0 });
  try {
    await complete(detail.value.id);
    showToast('已标记完成');
    await fetchDetail();
    resolve(true);
  } catch (error) {
    showToast('操作失败');
    console.error(error);
    resolve(false);
  } finally {
    confirming.value = false;
    closeToast();
  }
});

onMounted(() => {
  fetchDetail();
});
</script>

<style lang="scss" scoped>
@import '@/styles/variables.scss';

.appointment-detail-page {
  min-height: 100vh;
  background: $background-color;
  padding-bottom: 100px;
}

.content {
  padding: 12px;
}

// ========== 状态区域 ==========
.status-section {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  padding: 12px 4px;
  
  .status-left {
    flex-shrink: 0;
  }
  
  .status-icon {
    width: 44px;
    height: 44px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 24px;
    background: $background-color-light;
    
    &.status-pending { background: rgba($warning-color, 0.1); color: $warning-color; }
    &.status-confirmed { background: rgba($primary-color, 0.1); color: $primary-color; }
    &.status-cancelled { background: rgba($text-color-secondary, 0.1); color: $text-color-secondary; }
    &.status-completed { background: rgba($success-color, 0.1); color: $success-color; }
    &.status-noshow { background: rgba($danger-color, 0.1); color: $danger-color; }
  }
  
  .status-content {
    flex: 1;
    min-width: 0;
    
    .status-text {
      font-size: 18px;
      font-weight: bold;
      color: $text-color;
      margin-bottom: 4px;
    }
    
    .status-desc {
      font-size: 13px;
      color: $text-color-secondary;
      line-height: 1.4;
    }
  }
}

.info-group {
  margin-bottom: 12px;
  
  :deep(.van-cell) {
    background: $background-color-light;
  }
}

// ========== 时间块 ==========
.time-block {
  padding: 0 16px 16px;
  background: $background-color-light;
  
  .date {
    font-size: 14px;
    color: $text-color;
    margin-bottom: 4px;
  }
  
  .time {
    font-size: 20px;
    font-weight: bold;
    color: $primary-color;
  }
}

// ========== 房源块 ==========
.house-block {
  padding: 0 16px 16px;
  background: $background-color-light;
  display: flex;
  gap: 12px;
  align-items: center;
  cursor: pointer;
  
  &:active {
    background-color: #f9f9f9;
  }
  
  .house-info {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 4px;
    
    .title {
      font-size: 14px; 
      font-weight: bold;
      color: $text-color;
      line-height: 1.4;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
      text-overflow: ellipsis; 
    }
    
    .address {
      font-size: 12px;
      color: $text-color-secondary;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    
    .price {
      margin-top: 2px;
      
      .amount {
        font-size: 16px;
        font-weight: bold;
        color: $danger-color;
        
        &::before {
            content: '¥';
            font-size: 12px;
            margin-right: 2px;
        }
      }
      
      .unit {
        font-size: 12px;
        color: $text-color-secondary;
        margin-left: 2px;
      }
    }
  }
  
  .house-cover-image {
    background: $background-color;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 4px;
    overflow: hidden;
    
    .image-placeholder {
      width: 100%;
      height: 100%;
      display: flex;
      align-items: center;
      justify-content: center;
      color: $text-color-placeholder;
    }
  }
}

// ========== 操作栏 ==========
.action-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 10px 16px;
  padding-bottom: calc(10px + env(safe-area-inset-bottom));
  background: $background-color-light;
  border-top: 1px solid $border-color;
  z-index: 100;
  
  .btn-group {
    display: flex;
    gap: 12px;
  }
}

// ========== 对话框 ==========
:deep(.cancel-dialog) {
  .dialog-content {
    padding: 20px;
    
    .reason-tags {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-bottom: 16px;
      
      .reason-tag {
        padding: 6px 12px;
        background: $background-color;
        border-radius: 16px;
        font-size: 13px;
        color: $text-color-secondary;
        cursor: pointer;
        
        &.active {
          background: rgba($primary-color, 0.1);
          color: $primary-color;
        }
      }
    }

    .reason-input {
      background: $background-color;
      border-radius: 8px;
      padding: 12px;
      
      .van-field__control {
        font-size: 14px;
      }
    }
  }
}
</style>
