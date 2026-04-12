<template>
  <div class="appointment-detail-page">
    <van-nav-bar title="预约详情" left-arrow @click-left="$router.back()" fixed placeholder />
    
    <div class="content" v-if="detail">
      <!-- Status Badge - 极简设计 -->
      <!-- Status Section - 紧凑型横向设计 -->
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
      
      <!-- Time Card - 排版主导，不用渐变 -->
      <div class="card time-card">
        <div class="time-header">
          <span class="time-label">看房时间</span>
        </div>
        <div class="time-main">
          <div class="date">{{ formatDate(detail.appointDate, 'M月D日 dddd') }}</div>
          <div class="time">{{ detail.appointStart }} — {{ detail.appointEnd }}</div>
        </div>
      </div>
      
      <!-- House Info - 主要信息 -->
      <div class="card house-card primary-card" @click="navigateToHouse">
        <van-image
          width="110"
          height="82"
          :src="detail.houseImage || ''"
          radius="12"
          fit="cover"
          class="house-cover-image"
          show-error
          show-loading
        >
          <template #error>
            <div class="image-placeholder">
              <van-icon name="photo-o" size="24" />
            </div>
          </template>
          <template #loading>
            <div class="image-placeholder">
              <van-loading type="spinner" size="20" />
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
        <van-icon name="arrow" class="nav-arrow" />
      </div>
      
      <!-- More Info Card (Strategy A+F) -->
      <!-- More Info Card (Strategy A+F) -->
      <AppointmentMoreInfo :detail="detail" />
    </div>
    
    <!-- Action Bar - 毛玻璃效果 -->
    <div class="action-bar" v-if="showActions">
      <!-- 租客视角 -->
      <template v-if="isTenant">
        <!-- 待确认：可取消 -->
        <button
          type="button"
          v-if="detail.status === 0"
          class="btn btn-secondary"
          @click="handleCancel"
        >
          取消预约
        </button>
        <!-- 已确认：预约开始前2小时可取消 -->
        <button
          type="button"
          v-if="detail.status === 1 && canTenantCancel"
          class="btn btn-secondary"
          @click="handleCancel"
        >
          取消预约
        </button>
      </template>

      <!-- 房东视角 -->
      <template v-if="isLandlord">
        <!-- 待确认：可拒绝/确认 -->
        <div class="btn-group" v-if="detail.status === 0">
          <button type="button" class="btn btn-danger" @click="handleLandlordCancel">
            拒绝
          </button>
          <button type="button" class="btn btn-primary" @click="handleConfirm">
            确认预约
          </button>
        </div>
        <!-- 已确认：可标记完成/取消 -->
        <div class="btn-group" v-if="detail.status === 1">
          <button type="button" class="btn btn-danger" @click="handleLandlordCancel">
            取消预约
          </button>
          <button type="button" class="btn btn-primary" @click="handleComplete">
            确认看房完成
          </button>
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
      show-cancel-button
      :before-close="beforeConfirmDialogClose"
      confirm-button-text="确认接受"
      :confirm-button-disabled="confirming"
      class-name="confirm-dialog"
    >
      <div class="dialog-content">
        确定接受该看房预约吗？
      </div>
    </van-dialog>

    <!-- Complete Dialog -->
    <van-dialog
      v-model:show="showCompleteDialog"
      title="确认看房完成"
      show-cancel-button
      :before-close="beforeCompleteDialogClose"
      confirm-button-text="确认完成"
      :confirm-button-disabled="confirming"
      class-name="confirm-dialog"
    >
      <div class="dialog-content">
        确认租客已完成看房吗？
      </div>
    </van-dialog>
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
  // 租客：待确认可取消，已确认且预约前2小时可取消
  if (isTenant.value) {
    if (detail.value.status === 0) return true;
    if (detail.value.status === 1 && canTenantCancel.value) return true;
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
// ========== 设计系统变量 ==========
// ========== 设计系统变量 ==========
.appointment-detail-page {
  --primary-text: #000000;
  --secondary-text: #3c3c43;
  --tertiary-text: #8e8e93;
  --separator: #d1d1d6;
  --bg-primary: #ffffff;
  --bg-secondary: #f2f2f7;
  --accent-blue: #007aff;
  --accent-red: #ff3b30;
  --accent-orange: #ff9500;
  --accent-green: #34c759;

  min-height: 100vh;
  background: var(--bg-secondary);
  padding-bottom: 120px;
}

.content {
  padding: 16px 20px; // Reduced top padding back to 16px for compactness
}

// ========== 状态区域 - 紧凑横向 ==========
.status-section {
  display: flex;
  align-items: center; // Vertical align center
  gap: 16px;
  margin-bottom: 20px; // Reduce bottom margin
  padding: 4px 0 8px; // Reduce top/bottom padding
  
  .status-left {
    flex-shrink: 0;
  }
  
  .status-icon {
    width: 48px; // Smaller icon container (was 56)
    height: 48px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 24px; // Smaller icon
    background: rgba(0,0,0,0.03); 
    
    &.status-pending { background: rgba(255, 149, 0, 0.1); color: var(--accent-orange); }
    &.status-confirmed { background: rgba(0, 122, 255, 0.1); color: var(--accent-blue); }
    &.status-cancelled { background: rgba(142, 142, 147, 0.1); color: var(--tertiary-text); }
    &.status-completed { background: rgba(52, 199, 89, 0.1); color: var(--accent-green); }
    &.status-noshow { background: rgba(255, 59, 48, 0.1); color: var(--accent-red); }
  }
  
  .status-content {
    flex: 1;
    min-width: 0; // Fix text overflow
    
    .status-text {
      font-size: 20px; // Slightly smaller title (was 22)
      font-weight: 700;
      color: var(--primary-text);
      margin-bottom: 4px;
      line-height: 1.2;
    }
    
    .status-desc {
      font-size: 13px; // Smaller description
      color: var(--secondary-text);
      line-height: 1.4;
      display: -webkit-box;
      -webkit-line-clamp: 2; // Limit to 2 lines max
      line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }
  }
}

// ========== 卡片基础 ==========
.card {
  background: var(--bg-primary);
  border-radius: 18px;
  margin-bottom: 16px;
  overflow: hidden;
  border: 0.5px solid rgba(0,0,0,0.04);
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.04); // Lighter shadow
  
  // Unified style: no distinction needed between primary/secondary if we use the same subtle border+shadow
  &.primary-card, &.secondary-card {
     // Inherit base card styles
     border-bottom: 0.5px solid rgba(0,0,0,0.04);
  }
}

// ========== 时间卡片 - 排版主导 ==========
.time-card {
  padding: 24px;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.08);
  
  .time-header {
    margin-bottom: 12px;
    
    .time-label {
      font-size: 14px;
      color: var(--tertiary-text);
      font-weight: 500;
      /* removed uppercase and letter-spacing */
    }
  }
  
  .time-main {
    .date {
      font-size: 17px;
      color: var(--secondary-text);
      font-weight: 500;
      margin-bottom: 6px;
      letter-spacing: -0.4px;
    }
    
    .time {
      font-size: 32px;
      font-weight: 700;
      color: var(--primary-text);
      letter-spacing: -1px;
      font-variant-numeric: tabular-nums;
    }
  }
}

// ========== 房源卡片 ==========
.house-card {
  padding: 20px;
  display: flex;
  gap: 16px;
  align-items: flex-start;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
  
  &:active {
    transform: scale(0.98);
    box-shadow: 0 5px 20px rgba(0, 0, 0, 0.06);
  }
  
  .house-info {
    flex: 1;
    min-width: 0; /* Critical for text truncation in flex items */
    display: flex;
    flex-direction: column;
    gap: 4px; /* Slightly tighter gap to ensure fit */
    
    .title {
      font-size: 16px; 
      font-weight: 600;
      color: var(--primary-text);
      line-height: 1.4;
      margin-bottom: 2px;
      /* Line clamp */
      display: -webkit-box;
      -webkit-line-clamp: 2;
      line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
      text-overflow: ellipsis; 
      /* removed word-break: break-all */
    }
    
    .address {
      font-size: 14px;
      color: var(--tertiary-text);
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
      margin-top: 2px; // Improved spacing
    }
    
    .price {
      margin-top: auto;
      
      .amount {
        /* removed SF font family */
        font-size: 24px;
        font-weight: 700;
        color: var(--primary-text);
        letter-spacing: -0.5px;
        font-variant-numeric: tabular-nums;
        
        &::before {
            content: '¥';
            font-size: 0.6em;
            margin-right: 2px;
            font-weight: 500;
        }
      }
      
      .unit {
        font-size: 14px;
        color: var(--secondary-text);
        margin-left: 2px;
      }
    }
  }
  
  .house-cover-image {
    background: #f0f2f5;
    display: flex;
    align-items: center;
    justify-content: center;
    
    .image-placeholder {
      width: 100%;
      height: 100%;
      display: flex;
      align-items: center;
      justify-content: center;
      color: #dcdee0;
      background: #f7f8fa;
    }
  }
  
  .nav-arrow {
    color: var(--separator);
    margin-top: 30px;
  }
}



// ========== 操作栏 - 毛玻璃效果 ==========
.action-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 16px 20px;
  padding-bottom: calc(16px + env(safe-area-inset-bottom));
  background: rgba(255, 255, 255, 0.8);
  backdrop-filter: saturate(180%) blur(20px);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  border-top: 0.5px solid rgba(0, 0, 0, 0.08);
  z-index: 100;
  
  .btn {
    width: 100%;
    height: 50px;
    border-radius: 14px;
    border: none;
    font-size: 17px;
    font-weight: 600;
    letter-spacing: -0.4px;
    cursor: pointer;
    transition: all 0.2s ease;
    
    &:active {
      transform: scale(0.96);
    }
    
    &.btn-primary {
      background: var(--primary-text);
      color: #ffffff;
      
      &:active {
        background: #1a1a1a;
      }
    }
    
    &.btn-secondary {
      background: var(--bg-secondary);
      color: var(--primary-text);
      
      &:active {
        background: #e5e5ea;
      }
    }
    
    &.btn-danger {
      background: var(--bg-secondary);
      color: var(--accent-red);
      
      &:active {
        background: #ffe5e5;
      }
    }
  }
  
  .btn-group {
    display: flex;
    gap: 12px;
    
    .btn {
      flex: 1;
    }
  }
}

// ========== 对话框 ==========
:deep(.cancel-dialog) {
  .van-dialog__header {
    padding-top: 24px;
    font-size: 20px;
    font-weight: 700;
    letter-spacing: -0.5px;
  }
  
  .dialog-content {
    padding: 20px 20px 10px;
    
    .reason-tags {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-bottom: 16px;
      
      .reason-tag {
        padding: 6px 12px;
        background: #f5f5f5;
        border-radius: 16px;
        font-size: 13px;
        color: var(--secondary-text);
        cursor: pointer;
        transition: all 0.2s;
        
        &.active {
          background: rgba(0, 122, 255, 0.1);
          color: var(--accent-blue);
          font-weight: 500;
        }
      }
    }

    .reason-input {
      background: var(--bg-secondary);
      border-radius: 12px;
      padding: 12px;
      
      .van-field__control {
        font-size: 15px;
        line-height: 1.5;
      }
    }
  }
  
  .van-dialog__footer {
    .van-button {
      font-size: 17px;
      font-weight: 600;
      letter-spacing: -0.4px;
    }
  }
}
</style>
