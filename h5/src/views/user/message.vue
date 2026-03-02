<template>
  <div class="sys-message-page">
    <van-nav-bar
      title="消息通知"
      left-arrow
      fixed
      placeholder
      @click-left="onClickLeft"
    >
      <template #right>
        <span class="read-all-btn" @click="handleReadAll">全部已读</span>
      </template>
    </van-nav-bar>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <van-swipe-cell v-for="item in list" :key="item.id">
          <div 
            class="message-card" 
            :class="{ 'is-read': item.isRead }"
            @click="handleRead(item)"
          >
            <div class="icon-wrapper">
              <van-icon :name="getTypeIcon(item.type)" :color="getTypeColor(item.type)" size="24" />
            </div>
            <div class="content-wrapper">
              <div class="header">
                <span class="title">{{ item.title }}</span>
                <span class="time">{{ formatTime(item.createTime) }}</span>
              </div>
              <p class="desc">{{ item.content }}</p>
              <div class="footer" v-if="!item.isRead">
                <span class="dot"></span>
                <span class="status-text">未读</span>
              </div>
            </div>
          </div>
          <template #right>
            <van-button square text="删除" type="danger" class="delete-button" @click="handleDelete(item)" />
          </template>
        </van-swipe-cell>
      </van-list>
      <van-empty v-if="finished && list.length === 0" description="暂无通知" />
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { getSysMessageList, readSysMessage, readAllSysMessage, deleteSysMessage } from '@/api/sysMessage'
import dayjs from 'dayjs'

const router = useRouter()
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)

// 类型映射
// 1-系统通知 2-预约提醒 3-账单提醒 4-合同提醒 5-报修通知
const getTypeIcon = (type) => {
  const map = {
    1: 'volume-o',
    2: 'clock-o',
    3: 'bill-o',
    4: 'orders-o',
    5: 'tools'
  }
  return map[type] || 'comment-o'
}

const getTypeColor = (type) => {
  const map = {
    1: '#1989fa', // 蓝
    2: '#07c160', // 绿
    3: '#ff976a', // 橙
    4: '#7232dd', // 紫
    5: '#ee0a24'  // 红
  }
  return map[type] || '#666'
}

const formatTime = (time) => {
  return dayjs(time).format('MM-DD HH:mm')
}

const onLoad = async () => {
  try {
    const res = await getSysMessageList()
    if (refreshing.value) {
      list.value = []
      refreshing.value = false
    }
    
    const records = res.data?.records || []
    list.value = [...list.value, ...records]
    
    // 模拟全部加载完成
    loading.value = false
    finished.value = true
  } catch (error) {
    loading.value = false
    finished.value = true
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  onLoad()
}

const handleRead = async (item) => {
  if (item.isRead) return
  try {
    await readSysMessage(item.id)
    item.isRead = 1
  } catch (error) {
    console.error(error)
  }
}

const handleReadAll = async () => {
  try {
    await readAllSysMessage()
    list.value.forEach(item => item.isRead = 1)
    showToast('全部已读')
  } catch (error) {
    showToast('操作失败')
  }
}

const handleDelete = async (item) => {
  showConfirmDialog({
    title: '提示',
    message: '确定删除这条消息吗？',
  })
    .then(async () => {
      await deleteSysMessage(item.id)
      list.value = list.value.filter(i => i.id !== item.id)
      showToast('删除成功')
    })
    .catch(() => {
      // cancel
    })
}

const onClickLeft = () => router.back()

</script>

<style lang="scss" scoped>
$bg-page: #f7f8fa;
$border-color: #eee;

.sys-message-page {
  min-height: 100vh;
  background: $bg-page;
}

.read-all-btn {
  font-size: 14px;
  color: #666;
  &:active {
    opacity: 0.7;
  }
}

.message-card {
  display: flex;
  padding: 16px;
  background: #fff;
  border-bottom: 1px solid $border-color;
  transition: all 0.2s;

  &.is-read {
    opacity: 0.6;
    .dot {
      display: none;
    }
  }

  &:active {
    background-color: #fafafa;
  }

  .icon-wrapper {
    margin-right: 12px;
    padding-top: 2px;
  }

  .content-wrapper {
    flex: 1;

    .header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 6px;

      .title {
        font-size: 15px;
        font-weight: 500;
        color: #333;
      }

      .time {
        font-size: 12px;
        color: #999;
      }
    }

    .desc {
      font-size: 13px;
      color: #666;
      line-height: 1.5;
      margin-bottom: 6px;
    }

    .footer {
      display: flex;
      align-items: center;
      gap: 4px;
      
      .dot {
        width: 6px;
        height: 6px;
        background: #ee0a24;
        border-radius: 50%;
      }
      
      .status-text {
        font-size: 10px;
        color: #ee0a24;
      }
    }
  }
}

.delete-button {
  height: 100%;
}
</style>
