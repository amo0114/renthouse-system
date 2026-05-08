<template>
  <div class="history-page">
    <van-nav-bar
      title="浏览历史"
      left-arrow
      right-text="清空"
      fixed
      placeholder
      @click-left="onClickLeft"
      @click-right="handleClear"
    />

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div class="history-list">
          <van-swipe-cell
            v-for="(item, index) in list"
            :key="item.houseId"
            class="history-swipe-item"
          >
            <div
              class="history-item"
              @click="goToDetail(item.houseId)"
            >
              <van-image
                class="house-img"
                fit="cover"
                :src="item.coverUrl"
              />
              <div class="house-info">
                <div class="title van-multi-ellipsis--l2">{{ item.title }}</div>
                <div class="desc">
                  {{ item.area }}㎡ · {{ item.district }} · {{ item.roomNum }}室{{ item.hallNum }}厅{{ item.toiletNum }}卫
                </div>
                <div class="price-row">
                  <div class="price">
                    <span class="symbol">¥</span>
                    <span class="num">{{ item.rent }}</span>
                    <span class="unit">/月</span>
                  </div>
                  <div class="time">{{ formatTime(item.browseTime) }}</div>
                </div>
              </div>
            </div>
            <template #right>
              <van-button
                square
                text="删除"
                type="danger"
                class="delete-button"
                @click="handleDelete(item, index)"
              />
            </template>
          </van-swipe-cell>
        </div>
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { getHistoryPage, deleteHistory, clearHistory } from '@/api/history';
import { showConfirmDialog, showToast, showLoadingToast } from 'vant';
import dayjs from 'dayjs';
import { normalizeHistoryMediaFields } from '@/usecases/history/historyMedia';

const router = useRouter();
const list = ref([]);
const loading = ref(false);
const finished = ref(false);
const refreshing = ref(false);
const page = ref(1);
const pageSize = ref(10);
const seenHouseIds = ref(new Set());
const requestPending = ref(false);

const onClickLeft = () => {
  router.back();
};

const handleClear = () => {
  if (list.value.length === 0) {
    return showToast('暂无浏览记录');
  }
  
  showConfirmDialog({
    title: '提示',
    message: '确定要清空所有浏览历史吗？',
  })
    .then(async () => {
      const toast = showLoadingToast({ message: '清空...', forbidClick: true });
      try {
        await clearHistory();
        list.value = [];
        finished.value = true; // 清空后就没有更多了
        toast.close();
        showToast('已清空');
      } catch (error) {
        toast.close();
        console.error(error);
      }
    })
    .catch(() => {
      // on cancel
    });
};

const handleDelete = (item, index) => {
  // 这里的 id 应该是浏览记录的 id，但 VO 里没有返回 id，只有 houseId。
  // 如果后端 deleteHistory 接口接收的是 houseId，则传 item.houseId。
  // 如果接收的是 historyId，则后端 VO 必须返回 id。
  // 假设后端接口设计为接收 houseId 或者 VO 中补充 id。
  // 这里暂时假设 item.houseId (如果后端是根据 houseId 删除用户历史) 或者 item.id (如果 VO 补上了 id)
  // 根据之前的 VO 定义，没有 id。建议后端 VO 加上 id，或者接口改为按 houseId 删除。
  // 暂时传 houseId，用户可以自行调整后端。
  
  const deleteId = item.houseId; 

  showConfirmDialog({
    title: '提示',
    message: '确定删除这条浏览记录吗？',
  })
    .then(async () => {
      try {
        await deleteHistory(deleteId);
        list.value.splice(index, 1);
        showToast('删除成功');
      } catch (error) {
        console.error(error);
      }
    })
    .catch(() => {
      // on cancel
    });
};

const onLoad = async () => {
  if (requestPending.value || finished.value) return;
  requestPending.value = true;

  if (refreshing.value) {
    list.value = [];
    seenHouseIds.value = new Set();
    refreshing.value = false;
  }

  try {
    const res = await getHistoryPage({
      pageNo: page.value,
      pageSize: pageSize.value
    });
    
    const records = (res.data?.records || []).map(item => normalizeHistoryMediaFields(item));
    const total = res.data?.total || 0;
    records.forEach((item) => {
      const key = String(item.houseId ?? '');
      if (!key || seenHouseIds.value.has(key)) return;
      seenHouseIds.value.add(key);
      list.value.push(item);
    });
    page.value++;

    if (records.length === 0 || records.length < pageSize.value || list.value.length >= total) {
      finished.value = true;
    }
  } catch (error) {
    console.error('Failed to load history:', error);
    finished.value = true;
  } finally {
    requestPending.value = false;
    loading.value = false;
  }
};

const onRefresh = () => {
  finished.value = false;
  page.value = 1;
  list.value = [];
  seenHouseIds.value = new Set();
  onLoad();
};

const goToDetail = (houseId) => {
  router.push(`/house/${houseId}`);
};

const formatTime = (time) => {
  if (!time) return '';
  const date = dayjs(time);
  const now = dayjs();
  
  if (date.isSame(now, 'day')) {
    return date.format('HH:mm');
  } else if (date.isSame(now.subtract(1, 'day'), 'day')) {
    return '昨天 ' + date.format('HH:mm');
  } else if (date.isSame(now, 'year')) {
    return date.format('MM-DD HH:mm');
  } else {
    return date.format('YYYY-MM-DD');
  }
};
</script>

<style lang="scss" scoped>
.history-page {
  min-height: 100vh;
  background-color: #f7f8fa;
}

.history-list {
  padding: 12px;
}

.history-swipe-item {
  margin-bottom: 12px;
  border-radius: 8px;
  overflow: hidden; // 保证圆角
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.02);
}

.history-item {
  display: flex;
  background: #fff;
  padding: 12px;
  
  &:active {
    background-color: #fafafa;
  }

  .house-img {
    width: 100px;
    height: 75px;
    border-radius: 4px;
    flex-shrink: 0;
    margin-right: 12px;
  }

  .house-info {
    flex: 1;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    overflow: hidden;

    .title {
      font-size: 15px;
      color: #333;
      font-weight: 500;
      line-height: 1.4;
    }

    .desc {
      font-size: 12px;
      color: #888;
      margin: 4px 0;
    }

    .price-row {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
      margin-top: 4px;

      .price {
        color: #ff5000;
        font-weight: 600;
        
        .symbol {
          font-size: 12px;
        }
        .num {
          font-size: 16px;
        }
        .unit {
          font-size: 12px;
          color: #999;
          font-weight: normal;
        }
      }

      .time {
        font-size: 12px;
        color: #999;
      }
    }
  }
}

.delete-button {
  height: 100%;
}
</style>
