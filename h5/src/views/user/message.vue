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
              {{ item.title }}
              <span class="badge" v-if="item.isRead === 0">未读</span>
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
const seenIds = ref(new Set());
const loading = ref(false);
const finished = ref(false);
const refreshing = ref(false);
const pageNo = ref(1);
const pageSize = 10;
const total = ref(0);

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
    total.value = res.data.total || 0;

    if (refreshing.value) {
      list.value = [];
      seenIds.value = new Set();
      refreshing.value = false;
    }

    records.forEach((item) => {
      if (!seenIds.value.has(item.id)) {
        seenIds.value.add(item.id);
        list.value.push(item);
      }
    });
    loading.value = false;

    if (total.value > 0 && list.value.length >= total.value) {
      finished.value = true;
    } else if (records.length < pageSize) {
      finished.value = true;
    } else {
      pageNo.value++;
    }
  } catch (error) {
    loading.value = false;
    finished.value = true;
  }
};

const resetAndReload = () => {
  finished.value = false;
  loading.value = true;
  pageNo.value = 1;
  refreshing.value = true;
  onLoad();
};

const onRefresh = () => {
  resetAndReload();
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
  // 收到新消息时，直接重置列表
  resetAndReload();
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
  border-radius: 12px;
  border: 1px solid #eef2f7;
  box-shadow: 0 6px 16px rgba(15, 23, 42, 0.06);
  transition: transform 0.2s ease, opacity 0.2s ease;

  &.is-read {
    opacity: 0.72;
    .title {
      color: #6b7280;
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
      color: #1f2937;
      display: flex;
      align-items: center;
      gap: 8px;

      .badge {
        font-size: 11px;
        padding: 2px 6px;
        border-radius: 999px;
        color: #fff;
        background: #ee0a24;
        line-height: 1;
      }
    }

    .time {
      font-size: 11px;
      color: #6b7280;
      background: #f3f4f6;
      padding: 2px 6px;
      border-radius: 999px;
    }
  }

  .card-content {
    font-size: 14px;
    color: #4b5563;
    line-height: 1.6;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }
}
</style>
