<template>
  <div class="message-page">
    <van-nav-bar title="消息通知" left-arrow @click-left="$router.back()">
      <template #right>
        <span class="read-all" @click="handleReadAll">全部已读</span>
      </template>
    </van-nav-bar>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div 
          v-for="item in list" 
          :key="item.id" 
          class="message-card"
          :class="{ 'is-read': item.isRead === 1 }"
          @click="onClickItem(item)"
        >
          <div class="card-header">
            <span class="title">
              <i class="dot" v-if="item.isRead === 0"></i>
              {{ item.title }}
            </span>
            <span class="time">{{ formatTime(item.createTime) }}</span>
          </div>
          <div class="card-content">{{ item.content }}</div>
        </div>
        
        <van-empty v-if="finished && list.length === 0" description="暂无消息" />
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue';
import { useRouter } from 'vue-router';
import { showToast } from 'vant';
import { getSysMessageList, readSysMessage, readAllSysMessage } from '@/api/sysMessage';
import { useMessageStore } from '@/stores/message';
import dayjs from 'dayjs';

const router = useRouter();
const messageStore = useMessageStore();

const list = ref([]);
const loading = ref(false);
const finished = ref(false);
const refreshing = ref(false);
const pageNo = ref(1);
const pageSize = 10;

const formatTime = (time) => {
  if (!time) return '';
  return dayjs(time).format('MM-DD HH:mm');
};

const onLoad = async () => {
  try {
    const params = {
      pageNo: pageNo.value,
      pageSize: pageSize
    };
    const res = await getSysMessageList(params);
    const records = res.data.records;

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

const handleReadAll = async () => {
  try {
    await readAllSysMessage();
    showToast('已全部标记已读');
    const unreadCount = list.value.filter(item => item.isRead === 0).length;
    if (unreadCount > 0) {
      messageStore.decrementSys(unreadCount);
    }
    // 把本地列表都置为已读
    list.value.forEach(item => item.isRead = 1);
  } catch (error) {
    console.error(error);
  }
};

const onClickItem = async (item) => {
  // 1. 标记已读
  if (item.isRead === 0) {
    try {
      await readSysMessage(item.id);
      item.isRead = 1;
      messageStore.decrementSys(1);
    } catch (error) {
      console.error(error);
    }
  }

  // 2. 跳转业务详情
  if (item.bizType === 'APPOINTMENT' && item.bizId) {
    router.push(`/appointment/detail/${item.bizId}`);
  }
  // 其他类型按需添加
};

// 监听 WS 消息，自动刷新
const handleWsMessage = (e) => {
  const msg = e?.detail;
  if (msg?.type !== 'SYS_MESSAGE') return;
  // 收到新消息时，如果是当前页面，直接刷新列表
  onRefresh();
};

onMounted(() => {
  window.addEventListener('ws-message', handleWsMessage);
});

onUnmounted(() => {
  window.removeEventListener('ws-message', handleWsMessage);
});
</script>

<style lang="scss" scoped>
.message-page {
  min-height: 100vh;
  background: #f7f8fa;
}

.read-all {
  font-size: 14px;
  color: #16a085;
  cursor: pointer;
}

.message-card {
  background: #fff;
  margin: 12px;
  padding: 16px;
  border-radius: 8px;
  box-shadow: 0 1px 2px rgba(0,0,0,0.05);
  transition: opacity 0.2s;

  &.is-read {
    opacity: 0.7;
    .title {
      color: #666;
    }
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;

    .title {
      font-size: 16px;
      font-weight: bold;
      color: #333;
      display: flex;
      align-items: center;

      .dot {
        width: 8px;
        height: 8px;
        background: #ee0a24;
        border-radius: 50%;
        margin-right: 6px;
      }
    }

    .time {
      font-size: 12px;
      color: #999;
    }
  }

  .card-content {
    font-size: 14px;
    color: #555;
    line-height: 1.5;
  }
}
</style>
