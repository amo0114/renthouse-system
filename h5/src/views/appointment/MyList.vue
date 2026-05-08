<template>
  <div class="my-appointment-page">
    <van-nav-bar title="我的预约" left-arrow @click-left="$router.back()" fixed placeholder />
    
    <van-tabs v-model:active="activeTab" sticky @change="onTabChange" color="#16a085">
      <van-tab title="全部" :name="-1"></van-tab>
      <van-tab title="待确认" :name="0"></van-tab>
      <van-tab title="已确认" :name="1"></van-tab>
      <van-tab title="已完成" :name="3"></van-tab>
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
                <div class="house-title van-ellipsis">{{ item.houseTitle }}</div>
                <div class="house-addr van-ellipsis">{{ item.houseAddress }}</div>
              </div>
            </template>
          </AppointmentCard>
        </template>
        
        <van-empty v-else-if="finished" description="您还没有预约记录">
          <van-button round type="primary" class="bottom-button" @click="$router.push('/house')">
            去看房源
          </van-button>
        </van-empty>
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import AppointmentCard from '@/components/AppointmentCard.vue';
import { useAppointmentList } from '@/usecases/appointment/useAppointmentList';
import dayjs from 'dayjs';
import 'dayjs/locale/zh-cn';
import { appointmentStatusMap, getStatusTagType } from '@/utils/appointment';

dayjs.locale('zh-cn');

const router = useRouter();
const { fetchMyAppointmentPage } = useAppointmentList();
const activeTab = ref(-1);
const list = ref([]);
const loading = ref(false);
const finished = ref(false);
const refreshing = ref(false);
const pageNo = ref(1);
const pageSize = 10;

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
    
    // Ensure status is handled correctly if backend expects specific values or null
    const records = await fetchMyAppointmentPage(params);
    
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
</script>

<style lang="scss" scoped>
.my-appointment-page {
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

.house-title {
  font-size: 14px;
  color: #333;
  font-weight: 500;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  -webkit-box-orient: vertical;
}

.house-addr {
  font-size: 12px;
  color: #999;
  line-height: 1.3;
}

.bottom-button {
  width: 160px;
  height: 40px;
}
</style>
