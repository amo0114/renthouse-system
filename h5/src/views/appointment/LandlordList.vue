<template>
  <div class="landlord-appointment-page">
    <van-nav-bar title="预约管理" left-arrow @click-left="$router.back()" fixed placeholder />
    
    <van-tabs v-model:active="activeTab" sticky @change="onTabChange" color="#16a085">
      <van-tab title="全部" :name="-1"></van-tab>
      <van-tab title="待确认" :name="0"></van-tab>
      <van-tab title="已确认" :name="1"></van-tab>
      <van-tab title="已完成" :name="3"></van-tab>
      <van-tab title="已爽约" :name="4"></van-tab>
      <van-tab title="已取消" :name="2"></van-tab>
    </van-tabs>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <template v-if="list.length > 0">
          <AppointmentCard
            v-for="item in list"
            :key="item.id"
            @click="toDetail(item.id)"
          >
            <template #header>
              <span class="order-no">订单号：{{ String(item.id || '').slice(-8) }}</span>
              <van-tag :type="getStatusType(item.status)" size="medium">{{ getStatusText(item.status) }}</van-tag>
            </template>
            <template #body>
              <van-image
                class="house-cover"
                width="88"
                height="66"
                :src="item.houseImage"
                radius="8"
                fit="cover"
              />
              <div class="info-col">
                <div class="time-block">
                  <div class="date-row">{{ formatDate(item.appointDate) }}</div>
                  <div class="time-row">{{ item.appointStart }}-{{ item.appointEnd }}</div>
                </div>
                <div class="tenant-info">
                  <span class="name">{{ item.contactName }}</span>
                  <span class="phone" @click.stop v-if="item.contactPhone">
                    <a :href="`tel:${item.contactPhone}`">{{ item.contactPhone }}</a>
                  </span>
                </div>
                <div class="house-title van-ellipsis">{{ item.houseTitle }}</div>
              </div>
            </template>
            <template #footer v-if="item.status === 0">
              <van-button 
                size="small" 
                type="danger" 
                plain 
                round
                class="action-btn"
                @click.stop="onReject(item)"
              >拒绝/取消</van-button>
              <van-button 
                size="small" 
                type="primary" 
                round
                class="action-btn"
                @click.stop="onConfirm(item)"
              >确认预约</van-button>
            </template>
          </AppointmentCard>
        </template>
        
        <van-empty v-else-if="finished" description="暂无预约申请" />
      </van-list>
    </van-pull-refresh>

    <!-- Reject Dialog -->
    <van-dialog v-model:show="showRejectDialog" title="拒绝/取消预约" show-cancel-button @confirm="confirmReject">
      <div class="cancel-dialog-content">
        <van-field
          v-model="rejectReason"
          rows="3"
          autosize
          type="textarea"
          placeholder="请输入原因（必填）"
          class="reason-input"
        />
      </div>
    </van-dialog>

    <!-- Confirm Dialog -->
    <van-dialog
      v-model:show="showConfirmDialog"
      title="确认预约"
      message="确认接受该预约吗？"
      message-align="center"
      show-cancel-button
      :before-close="beforeConfirmDialogClose"
      confirm-button-text="确认接受"
      :confirm-button-disabled="confirming"
    />
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import AppointmentCard from '@/components/AppointmentCard.vue';
import { showToast, showLoadingToast, closeToast } from 'vant';
import dayjs from 'dayjs';
import 'dayjs/locale/zh-cn';
import { appointmentStatusMap, getStatusTagType } from '@/utils/appointment';
import { useAppointmentDetail } from '@/usecases/appointment/useAppointmentDetail';
import { useAppointmentList } from '@/usecases/appointment/useAppointmentList';

dayjs.locale('zh-cn');

const router = useRouter();
const activeTab = ref(-1);
const list = ref([]);
const loading = ref(false);
const finished = ref(false);
const refreshing = ref(false);
const pageNo = ref(1);
const pageSize = 10;

const showRejectDialog = ref(false);
const showConfirmDialog = ref(false);
const rejectReason = ref('');
const currentItem = ref(null);
const confirmItem = ref(null);
const confirming = ref(false);

const { confirm, landlordCancel } = useAppointmentDetail();
const { fetchLandlordAppointmentPage } = useAppointmentList();

const getStatusText = (status) => appointmentStatusMap[status]?.text || '未知';
const getStatusType = (status) => getStatusTagType(status);

const formatDate = (dateStr) => {
  if (!dateStr) return '';
  return dayjs(dateStr).format('YYYY-MM-DD (dddd)');
};

const onLoad = async () => {
  try {
    const params = {
      pageNo: pageNo.value,
      pageSize: pageSize,
      status: activeTab.value === -1 ? undefined : activeTab.value
    };
    
    const records = await fetchLandlordAppointmentPage(params);
    
    if (refreshing.value) {
      list.value = [];
      refreshing.value = false;
    }
    
    list.value.push(...records);
    loading.value = false;
    
    if (records.length < pageSize) {
      finished.value = true;
    } else {
      pageNo.value++;
    }
  } catch (error) {
    loading.value = false;
    finished.value = true;
  }
};

const onRefresh = () => {
  finished.value = false;
  loading.value = true;
  pageNo.value = 1;
  onLoad();
};

const onTabChange = () => {
  list.value = [];
  pageNo.value = 1;
  loading.value = true;
  finished.value = false;
  onLoad();
};

const toDetail = (id) => {
  router.push(`/appointment/detail/${id}`);
};

const onConfirm = (item) => {
  confirmItem.value = item;
  showConfirmDialog.value = true;
};

const onReject = (item) => {
  currentItem.value = item;
  rejectReason.value = '';
  showRejectDialog.value = true;
};

const confirmReject = async () => {
  if (!rejectReason.value) {
     showToast('请输入原因');
     setTimeout(() => showRejectDialog.value = true, 100);
     return;
  }
  try {
    await landlordCancel(currentItem.value.id, { reason: rejectReason.value });
    showToast('已拒绝');
    onRefresh();
  } catch (error) {
    console.error(error);
  }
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
    await confirm(confirmItem.value.id);
    showToast('已确认');
    onRefresh();
    resolve(true);
  } catch (error) {
    console.error(error);
    showToast('操作失败');
    resolve(false);
  } finally {
    confirming.value = false;
    closeToast();
  }
});
</script>

<style lang="scss" scoped>
.landlord-appointment-page {
  min-height: 100vh;
  background: #f7f8fa;
}

.order-no {
  font-size: 12px;
  color: #999;
}

.house-cover {
  flex-shrink: 0;
  border-radius: 8px;
  background: #f5f5f5;
}

.info-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6px;
  overflow: hidden;
}

.time-block {
  .date-row {
    font-size: 14px;
    font-weight: 600;
    color: #333;
    margin-bottom: 2px;
  }
  .time-row {
    font-size: 13px;
    color: #666;
  }
}

.tenant-info {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  background: #f0f9eb;
  color: #67c23a;
  padding: 4px 8px;
  border-radius: 4px;
  align-self: flex-start;
}

.tenant-info .name {
  font-weight: 600;
}

.tenant-info .phone a {
  color: inherit;
  text-decoration: none;
}

.house-title {
  font-size: 12px;
  color: #999;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.action-btn {
  min-width: 80px;
}

.cancel-dialog-content {
    padding: 16px;
    .reason-input {
        background: #f7f8fa;
        border-radius: 8px;
        padding: 8px;
    }
}
</style>
