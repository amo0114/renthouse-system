<template>
  <div class="landlord-houses-page">
    <van-nav-bar
      title="我的房源"
      left-arrow
      fixed
      placeholder
      @click-left="onClickLeft"
      @click-right="onClickRight"
    >
      <template #right>
        <van-icon name="plus" size="18" />
      </template>
    </van-nav-bar>

    <van-tabs v-model:active="activeTab" sticky offset-top="46px" @click-tab="onTabChange">
      <van-tab title="全部" name="" />
      <van-tab title="已发布" :name="1" />
      <van-tab title="审核中" :name="0" />
      <van-tab title="已下架" :name="-1" />
    </van-tabs>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div class="house-card" v-for="house in list" :key="house.id" @click="goDetail(house.id)">
          <div class="card-content">
            <div class="card-cover">
              <van-image :src="house.coverUrl" fit="cover" lazy-load class="cover-img">
                <template #error>
                  <div class="img-placeholder">
                    <van-icon name="photo-o" size="20" />
                  </div>
                </template>
              </van-image>
              <div class="status-tag" :class="getStatusClass(house.status)">
                {{ getStatusText(house.status) }}
              </div>
            </div>

            <div class="card-info">
              <div class="main-info">
                <div class="title">{{ house.title }}</div>
                <div class="desc">
                  {{ house.area }}㎡ / {{ house.district }} / {{ house.roomNum }}室{{ house.hallNum }}厅
                </div>
                <div class="price-row">
                  <div class="price">
                    <span class="currency">¥</span>
                    <span class="num">{{ house.rent }}</span>
                    <span class="unit">/月</span>
                  </div>
                  <div class="views">
                    <van-icon name="eye-o" /> {{ house.viewCount || 0 }}
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="card-actions">
            <van-button size="small" round @click.stop="goEdit(house)">编辑</van-button>
            <van-button 
              v-if="house.status === 1 || house.status === -1"
              size="small" 
              round 
              :type="house.status === 1 ? 'warning' : 'success'"
              @click.stop="handleStatus(house)"
            >
              {{ house.status === 1 ? '下架' : '上架' }}
            </van-button>
            <van-button size="small" round type="danger" @click.stop="handleDelete(house)">删除</van-button>
          </div>
        </div>
        
        <van-empty v-if="finished && list.length === 0" description="暂无房源" />
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { getLandlordHouseList, toggleHouseStatus, deleteHouse } from '@/api/landlord'
import { normalizeFileUrl } from '@/utils/fileUrl'

const router = useRouter()
const activeTab = ref('') // '' | 1 | 0 | -1
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const page = ref(1)

// 状态字典
const statusMap = {
  1: { text: '已发布', class: 'status-published' },
  0: { text: '审核中', class: 'status-auditing' },
  [-1]: { text: '已下架', class: 'status-offline' },
  2: { text: '审核驳回', class: 'status-rejected' }
}

const getStatusText = (status) => statusMap[status]?.text || '未知'
const getStatusClass = (status) => statusMap[status]?.class || ''

const onLoad = async () => {
  try {
    const params = {
      current: page.value,
      size: 10,
      status: activeTab.value !== '' ? activeTab.value : undefined
    }
    
    const res = await getLandlordHouseList(params)
    const records = (res.data?.records || []).map(house => ({
      ...house,
      coverUrl: normalizeFileUrl(house.coverUrl)
    }))
    
    if (refreshing.value) {
      list.value = records
      refreshing.value = false
    } else {
      list.value.push(...records)
    }

    page.value++
    if (records.length < 10) {
      finished.value = true
    }
    loading.value = false
  } catch (error) {
    loading.value = false
    finished.value = true
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  page.value = 1
  refreshing.value = true // Ensure refreshing state is true for pull-refresh
  onLoad()
}

const onTabChange = () => {
  list.value = []
  page.value = 1
  finished.value = false
  loading.value = true
  onLoad()
}

// 按钮操作
const onClickLeft = () => router.back()
const onClickRight = () => router.push('/landlord/publish')

const goDetail = (id) => router.push(`/house/${id}`)
const goEdit = (house) => router.push({ path: '/landlord/publish', query: { id: house.id } })

const handleStatus = (house) => {
  const actionText = house.status === 1 ? '下架' : '上架'
  showConfirmDialog({
    title: '提示',
    message: `确定要${actionText}该房源吗？`
  }).then(async () => {
    try {
      await toggleHouseStatus(house.id)
      showToast(`${actionText}成功`)
      // 简单起见，刷新列表。也可以只更新当前项状态
      onRefresh()
    } catch (error) {
      // error handled by request interceptor
    }
  }).catch(() => {})
}

const handleDelete = (house) => {
  showConfirmDialog({
    title: '警告',
    message: '确定要永久删除该房源吗？删除后不可恢复。'
  }).then(async () => {
    try {
      await deleteHouse(house.id)
      showToast('删除成功')
      list.value = list.value.filter(item => item.id !== house.id)
    } catch (error) {
      // error
    }
  }).catch(() => {})
}
</script>

<style lang="scss" scoped>
// 使用全局变量
$primary: $primary-color;
$bg-page: $background-color;
$text-main: $text-color;
$text-sub: $text-color-secondary;
$danger: $danger-color;
$warning: $warning-color;

.landlord-houses-page {
  min-height: 100vh;
  background: $bg-page;
}

.house-card {
  margin: 12px 16px;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 1px 4px rgba(0,0,0,0.05);

  .card-content {
    display: flex;
    padding: 12px;
    
    .card-cover {
      position: relative;
      width: 100px;
      height: 75px;
      border-radius: 4px;
      overflow: hidden;
      flex-shrink: 0;
      background: #f5f5f5;

      .cover-img {
        width: 100%;
        height: 100%;
      }
      
      .img-placeholder {
        display: flex;
        align-items: center;
        justify-content: center;
        width: 100%;
        height: 100%;
        color: #ccc;
      }

      .status-tag {
        position: absolute;
        top: 0;
        left: 0;
        padding: 2px 6px;
        font-size: 10px;
        color: #fff;
        border-bottom-right-radius: 4px;
        z-index: 1;

        &.status-published { background: $primary; }
        &.status-auditing { background: $warning; }
        &.status-offline { background: #999; }
        &.status-rejected { background: $danger; }
      }
    }

    .card-info {
      flex: 1;
      margin-left: 12px;
      display: flex;
      flex-direction: column;
      justify-content: space-between;

      .title {
        font-size: 15px;
        font-weight: 600;
        color: $text-main;
        margin-bottom: 4px;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
        overflow: hidden;
      }

      .desc {
        font-size: 12px;
        color: $text-sub;
      }

      .price-row {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-top: 6px;

        .price {
          color: $danger;
          font-weight: 600;
          .currency { font-size: 12px; }
          .num { font-size: 16px; }
          .unit { font-size: 12px; color: $text-sub; font-weight: normal; }
        }

        .views {
          font-size: 11px;
          color: $text-sub;
          display: flex;
          align-items: center;
          gap: 2px;
        }
      }
    }
  }

  .card-actions {
    border-top: 1px solid #f5f5f5;
    padding: 8px 12px;
    display: flex;
    justify-content: flex-end;
    gap: 8px;
    
    :deep(.van-button) {
      height: 28px;
      padding: 0 12px;
      font-size: 12px;
    }
  }
}
</style>
