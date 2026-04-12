<template>
  <div class="collection-page">
    <!-- 导航栏 -->
    <van-nav-bar 
      :title="editMode ? `已选 ${selectedIds.length} 项` : '我的收藏'" 
      :left-arrow="!editMode"
      fixed 
      placeholder 
      @click-left="handleBack" 
      z-index="100"
    >
      <template #right>
        <div 
          class="nav-right" 
          :class="{ 'active': editMode }"
          @click="toggleEditMode"
        >
          {{ editMode ? '完成' : '管理' }}
        </div>
      </template>
    </van-nav-bar>

    <!-- 批量操作控制栏 (吸顶) -->
    <transition name="van-slide-down">
      <div class="batch-bar" v-if="editMode">
        <div class="batch-left" @click="toggleSelectAll">
          <van-checkbox :model-value="isAllSelected" @click.stop="toggleSelectAll">
            全选
          </van-checkbox>
        </div>
        <div class="batch-actions">
          <van-button 
            plain 
            size="small" 
            type="danger"
            round
            :disabled="selectedIds.length === 0"
            @click="handleBatchRemove"
          >
            删除 {{ selectedIds.length > 0 ? `(${selectedIds.length})` : '' }}
          </van-button>
        </div>
      </div>
    </transition>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <!-- 列表动画包裹 -->
        <transition-group name="list-anim" tag="div" class="list-container">
          <div
            class="house-card"
            v-for="(house, index) in list"
            :key="house.id"
            :class="{ 
              'disabled-card': house.status !== 1,
              'edit-mode': editMode,
              'selected': editMode && selectedIds.includes(house.id)
            }"
            @click="handleCardClick(house.id)"
          >
            <!-- 1. 编辑模式选择遮罩 (左侧) -->
            <div class="select-area" v-if="editMode">
              <van-checkbox :model-value="selectedIds.includes(house.id)" />
            </div>

            <!-- 2. 核心内容区 -->
            <div class="card-inner-wrapper">
              <!-- 封面图 -->
              <div class="card-cover">
                <van-image 
                  :src="house.coverUrl" 
                  fit="cover" 
                  lazy-load
                  class="cover-img"
                >
                  <template v-slot:loading>
                    <div class="img-placeholder"><van-loading type="spinner" size="20" /></div>
                  </template>
                  <template v-slot:error>
                    <div class="img-placeholder"><van-icon name="photo-fail" size="20" color="#dcdee0"/></div>
                  </template>
                </van-image>
                
                <!-- 状态标签 (渐变色) -->
                <div 
                  class="status-tag" 
                  :class="getStatusClass(house.status)"
                  v-if="house.status !== 1"
                >
                  {{ house.statusDesc || '不可用' }}
                </div>
              </div>
              
              <!-- 文本信息 -->
              <div class="card-info">
                <div class="header-row">
                  <div class="title">{{ house.title }}</div>
                  <!-- 单个删除按钮 (仅非编辑模式显示) -->
                  <div 
                    class="delete-btn" 
                    v-if="!editMode"
                    @click.stop="handleRemove(house, index)"
                  >
                    <van-icon name="delete-o" />
                  </div>
                </div>
                
                <div class="desc">
                  {{ house.area }}㎡ · {{ house.district }} · {{ house.roomNum }}室{{ house.hallNum }}厅{{ house.toiletNum }}卫
                </div>
                
                <!-- 房东 & 时间 -->
                <div class="meta-row">
                  <span class="landlord" v-if="house.landlordName">
                    <van-icon name="user-o" /> {{ house.landlordName }}
                  </span>
                  <span class="collected-time" v-if="house.collectedTime">
                    {{ formatCollectedTime(house.collectedTime) }}
                  </span>
                </div>
                
                <!-- 智能状态提示 -->
                <div class="unavailable-tips" v-if="house.status !== 1">
                  <div class="reason-row" v-if="house.unavailableReason">
                    <van-icon name="info-o" /> {{ house.unavailableReason }}
                  </div>
                  <div class="tips-text" v-else>
                    {{ getStatusTip(house.status) }}
                  </div>
                </div>

                <!-- 价格 -->
                <div class="price-row">
                  <div class="price">
                    <span class="currency">¥</span>
                    <span class="num">{{ house.rent }}</span>
                    <span class="unit">/月</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </transition-group>

        <!-- 空状态 -->
        <van-empty 
          v-if="!loading && list.length === 0" 
          description="暂无收藏房源"
          class="custom-empty"
        >
          <template #image>
            <van-icon name="star-o" size="80" color="#f0f2f5" />
          </template>
          <van-button 
            round 
            type="primary" 
            color="linear-gradient(to right, #16a085, #1abc9c)"
            class="empty-button"
            @click="goExplore"
          >
            去发现好房
          </van-button>
        </van-empty>
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { showConfirmDialog, showToast, showLoadingToast, closeToast } from 'vant'
import { getFavoriteList, removeFavorite } from '@/api/favorite'

const router = useRouter()

// ================= 状态管理 =================
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const page = ref(1)

const editMode = ref(false)
const selectedIds = ref([])

// ================= 计算属性 =================
const isAllSelected = computed(() => {
  return list.value.length > 0 && selectedIds.value.length === list.value.length
})

// ================= 核心逻辑 =================
const onLoad = async () => {
  try {
    const params = { pageNo: page.value, pageSize: 10 }
    const res = await getFavoriteList(params)
    const { records, total } = res.data
    
    if (refreshing.value) {
      list.value = records
      refreshing.value = false
    } else {
      list.value.push(...records)
    }
    
    page.value++
    if (list.value.length >= total) finished.value = true
  } catch (error) {
    console.error(error)
    finished.value = true
  } finally {
    loading.value = false
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  page.value = 1
  selectedIds.value = [] // 刷新时重置选择
  if (editMode.value) editMode.value = false // 刷新时退出编辑模式
  onLoad()
}

// 统一点击处理
const handleCardClick = (id) => {
  if (editMode.value) {
    toggleSelect(id)
  } else {
    router.push(`/house/${id}`)
  }
}

const toggleEditMode = () => {
  editMode.value = !editMode.value
  if (!editMode.value) {
    selectedIds.value = []
  }
}

const toggleSelect = (id) => {
  const index = selectedIds.value.indexOf(id)
  if (index > -1) selectedIds.value.splice(index, 1)
  else selectedIds.value.push(id)
}

const toggleSelectAll = () => {
  if (isAllSelected.value) {
    selectedIds.value = []
  } else {
    selectedIds.value = list.value.map(item => item.id)
  }
}

// ================= 删除逻辑 (优化版) =================
const handleRemove = (house, index) => {
  showConfirmDialog({
    title: '提示',
    message: '确认取消收藏该房源吗？',
    confirmButtonColor: '#ef4444',
  }).then(async () => {
    const toast = showLoadingToast({ message: '处理中...', forbidClick: true })
    try {
      await removeFavorite(house.id)
      list.value.splice(index, 1) // 列表动画会自动触发
      showToast('已取消收藏')
    } catch (error) {
      console.error(error)
    } finally {
      toast.close()
    }
  }).catch(() => {})
}

const handleBatchRemove = () => {
  showConfirmDialog({
    title: '批量删除',
    message: `确定要删除选中的 ${selectedIds.value.length} 个房源吗？`,
    confirmButtonColor: '#ef4444',
  }).then(async () => {
    const toast = showLoadingToast({ message: '批量删除中...', forbidClick: true, duration: 0 })
    try {
      // 并发删除 (如果后端有批量接口请替换此处)
      const deletePromises = selectedIds.value.map(id => 
        removeFavorite(id).catch(err => ({ error: err, id })) 
      )
      
      await Promise.all(deletePromises)
      
      // 过滤掉已删除的项
      list.value = list.value.filter(item => !selectedIds.value.includes(item.id))
      
      toast.close()
      showToast('操作成功')
      
      // 重置状态
      selectedIds.value = []
      editMode.value = false
      
      // 如果删空了，尝试重新加载一页填补（可选）
      if (list.value.length < 5 && !finished.value) {
        onLoad()
      }
    } catch (error) {
      toast.close()
      console.error(error)
      showToast('部分删除失败，请重试')
    }
  }).catch(() => {})
}

const handleBack = () => {
  router.back()
}

const goExplore = () => {
  router.push('/house')
}

// ================= 工具函数 =================
const getStatusClass = (status) => {
  switch (status) {
    case 0: return 'status-auditing' // 审核中
    case 2: return 'status-rented'   // 已租出
    case 3: return 'status-off'      // 已下架
    default: return 'status-default'
  }
}

const getStatusTip = (status) => {
  if (status === 0) return '房源正在审核中，请耐心等待'
  if (status === 2) return '房源已租出，看看其他相似房源吧'
  if (status === 3) return '房源已下架，建议取消收藏'
  return '当前房源不可用'
}

const formatCollectedTime = (time) => {
  if (!time) return ''
  const diff = Date.now() - new Date(time).getTime()
  const minutes = Math.floor(diff / 60000)
  const hours = Math.floor(minutes / 60)
  const days = Math.floor(hours / 24)
  
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes}分钟前`
  if (hours < 24) return `${hours}小时前`
  if (days < 30) return `${days}天前`
  return time.split('T')[0]
}
</script>

<style lang="scss" scoped>
// Mixin
@mixin text-ellipsis($lines: 1) {
  display: -webkit-box;
  -webkit-line-clamp: $lines;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

// 使用全局变量
$primary: $primary-color;
$danger: $danger-color;
$bg-page: $background-color;
$card-radius: $border-radius-lg;

.collection-page {
  min-height: 100vh;
  background: $bg-page;
  padding-bottom: calc(20px + env(safe-area-inset-bottom));
}

.nav-right {
  font-size: 14px;
  color: $primary;
  padding: 4px 8px;
  border-radius: 4px;
  transition: all 0.2s;
  
  &:active { opacity: 0.6; }
  &.active { font-weight: 600; }
}

// 批量操作栏
.batch-bar {
  position: fixed; // 改为 fixed 确保吸顶稳定
  top: var(--van-nav-bar-height);
  left: 0; right: 0;
  z-index: 99;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
  padding: 10px 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.03);
  
  .batch-left {
    display: flex;
    align-items: center;
    font-size: 14px;
    height: 100%;
    padding-right: 20px; // 增加点击热区
  }
}

// 列表容器
.list-container {
  display: flex;
  flex-direction: column;
}

// 房源卡片
.house-card {
  background: #fff;
  margin: 10px 12px;
  border-radius: $card-radius;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.02);
  overflow: hidden;
  transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
  display: flex;
  
  // 交互反馈
  &:active:not(.edit-mode) {
    transform: scale(0.98);
    background-color: #fafafa;
  }
  
  // 选中态
  &.selected {
    background-color: #f0fdfa; // 选中时淡淡的绿色背景
    box-shadow: 0 0 0 1px $primary; // 选中描边
  }

  // 不可用态
  &.disabled-card {
    .cover-img { opacity: 0.8; filter: grayscale(30%); }
    .price { color: #999 !important; }
  }

  // 编辑模式：左侧滑入选择框
  .select-area {
    width: 44px;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    animation: fadeIn 0.3s ease;
  }

  .card-inner-wrapper {
    flex: 1;
    display: flex;
    padding: 12px;
    min-width: 0; // 防止 flex 子项溢出
  }

  .card-cover {
    width: 110px;
    height: 82px;
    flex-shrink: 0;
    border-radius: 8px;
    overflow: hidden;
    position: relative;
    background: #f5f5f5;

    .img-placeholder {
      width: 100%; height: 100%;
      display: flex; align-items: center; justify-content: center;
    }

    .status-tag {
      position: absolute;
      top: 0; left: 0;
      font-size: 10px;
      padding: 3px 8px;
      border-bottom-right-radius: 8px;
      color: #fff;
      font-weight: 600;
      z-index: 2;
      box-shadow: 0 2px 4px rgba(0,0,0,0.1);

      &.status-auditing { background: linear-gradient(135deg, #f59e0b, #f97316); }
      &.status-rented { background: linear-gradient(135deg, #9ca3af, #6b7280); }
      &.status-off { background: linear-gradient(135deg, #ef4444, #dc2626); }
      &.status-default { background: rgba(0, 0, 0, 0.6); }
    }
  }

  .card-info {
    flex: 1;
    margin-left: 12px;
    display: flex;
    flex-direction: column;
    justify-content: space-between;

    .header-row {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 8px;
      
      .title {
        flex: 1;
        font-size: 15px;
        font-weight: 600;
        color: #333;
        line-height: 1.4;
        @include text-ellipsis(2);
      }

      .delete-btn {
        padding: 4px;
        margin: -4px -4px 0 0;
        color: #ccc;
        
        &:active { color: $danger; }
      }
    }

    .desc {
      font-size: 12px;
      color: #888;
      margin: 6px 0;
    }

    .meta-row {
      display: flex;
      align-items: center;
      gap: 8px;
      font-size: 11px;
      color: #999;
    }

    .unavailable-tips {
      margin-top: 4px;
      .tips-text { font-size: 11px; color: #999; }
      .reason-row {
        font-size: 11px; color: $danger;
        display: flex; align-items: center; gap: 4px;
        background: rgba($danger, 0.05);
        padding: 2px 6px; border-radius: 4px;
        width: fit-content;
      }
    }

    .price-row {
      display: flex;
      justify-content: flex-end;
      align-items: baseline;
      margin-top: auto;
      
      .price {
        color: #ff525d;
        font-weight: 600;
        .currency { font-size: 12px; margin-right: 1px; }
        .num { font-size: 17px; font-weight: 700; }
        .unit { font-size: 12px; color: #999; font-weight: normal; }
      }
    }
  }
}

// 动画相关
.list-anim-enter-active,
.list-anim-leave-active {
  transition: all 0.4s ease;
}
.list-anim-enter-from,
.list-anim-leave-to {
  opacity: 0;
  transform: translateX(-30px); // 左滑消失
}
// 确保删除时后面的元素平滑移动
.list-anim-leave-active {
  position: absolute; 
  width: calc(100% - 24px); // 减去 margin
}

.van-slide-down-enter-active,
.van-slide-down-leave-active {
  transition: all 0.3s ease;
}
.van-slide-down-enter-from,
.van-slide-down-leave-to {
  transform: translateY(-100%);
  opacity: 0;
}

@keyframes fadeIn {
  from { opacity: 0; width: 0; }
  to { opacity: 1; width: 44px; }
}

// Mixin

.empty-button {
  padding: 0 32px;
  margin-top: 16px;
  height: 36px;
}
</style>
