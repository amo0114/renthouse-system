<template>
  <div class="house-detail-page">
    <!-- 导航栏：滚动时渐变显示 -->
    <van-nav-bar
      fixed
      :title="showNavTitle ? house.title : ''"
      left-arrow
      :border="false"
      @click-left="router.back()"
      :class="['nav-bar', { 'nav-bar-solid': showNavTitle }]"
    >
      <template #right>
        <van-icon 
          name="share-o" 
          size="20" 
          @click="handleShare"
        />
      </template>
    </van-nav-bar>

    <!-- 轮播图区域 -->
    <div class="banner-section">
      <van-swipe
        class="banner-swipe"
        :autoplay="4000"
        @change="onSwipeChange"
        v-if="house.images && house.images.length > 0"
      >
        <van-swipe-item v-for="(img, index) in house.images" :key="index">
          <van-image class="swipe-img" :src="img" fit="cover" />
        </van-swipe-item>
      </van-swipe>
      
      <!-- 自定义指示器 -->
      <div class="banner-indicator" v-if="house.images && house.images.length > 0">
        <span>{{ currentImageIndex + 1 }} / {{ house.images.length }}</span>
      </div>
      
      <!-- VR看房入口 -->
      <div class="vr-entry" v-if="house.hasVR" @click="openVR">
        <van-icon name="video-o" size="14" />
        <span>VR看房</span>
      </div>

      <!-- 已租水印 -->
      <div class="watermark-container" v-if="house.status === 2">
        <div class="watermark-row" v-for="i in 5" :key="i">
           <div class="watermark-item" v-for="j in 5" :key="j">已出租</div>
        </div>
      </div>
    </div>

    <!-- 主内容区 -->
    <div class="content" ref="contentRef">
      <!-- 基本信息卡片 -->
      <section class="card main-card">
        <h1 class="house-title">{{ house.title }}</h1>
        
        <div class="price-row">
          <div class="price">
            <em>{{ house.monthlyRent }}</em>
            <span>元/月</span>
          </div>
          <div class="payment-info">
            {{ house.payMethodLabel }}
          </div>
        </div>

        <div class="tags" v-if="house.tags?.length">
          <span v-for="tag in house.tags" :key="tag">{{ tag }}</span>
        </div>

        <div class="info-grid">
          <div class="info-item">
            <label>户型</label>
            <span>{{ house.roomTypeStr }}</span>
          </div>
          <div class="info-item">
            <label>面积</label>
            <span>{{ house.area }}㎡</span>
          </div>
          <div class="info-item">
            <label>楼层</label>
            <span>{{ house.floorStr }}</span>
          </div>
          <div class="info-item">
            <label>朝向</label>
            <span>{{ house.orientationLabel }}</span>
          </div>
          <div class="info-item">
            <label>入住</label>
            <span>{{ house.checkInTime || '随时' }}</span>
          </div>
          <div class="info-item">
            <label>租期</label>
            <span>{{ house.minLease ? house.minLease + '个月起' : '暂无' }}</span>
          </div>
        </div>
      </section>

      <!-- 位置信息 -->
      <section class="card" @click="openMap">
        <div class="section-row">
          <div class="section-left">
            <h3 class="section-title">
              <i class="title-dot"></i>
              位置交通
            </h3>
            <p class="address">{{ house.address }}</p>
            <div class="subway-info" v-if="house.subway">
              <van-icon name="guide-o" size="12" />
              <span>{{ house.subway }}</span>
            </div>
          </div>
          <van-icon name="arrow" class="section-arrow" />
        </div>
      </section>

      <!-- 房屋配置 -->
      <section class="card">
        <h3 class="section-title">
          <i class="title-dot"></i>
          房屋配置
        </h3>
        <div class="facility-grid">
          <div 
            v-for="item in facilities" 
            :key="item.name"
            :class="['facility-item', { disabled: !item.has }]"
          >
            <span :class="item.icon" style="font-size: 20px; margin-bottom: 6px;"></span>
            <span>{{ item.name }}</span>
          </div>
        </div>
      </section>

      <!-- 房源描述 -->
      <section class="card" v-if="house.description">
        <h3 class="section-title">
          <i class="title-dot"></i>
          房源描述
        </h3>
        <p class="description">{{ house.description }}</p>
      </section>

      <!-- 房东信息 -->
      <section class="card landlord-card" v-if="house.landlord && house.landlordId !== userStore.userInfo?.id">
        <div class="landlord-info">
          <van-image
            round
            width="48"
            height="48"
            :src="house.landlord.avatar"
            fit="cover"
          />
          <div class="landlord-detail">
            <div class="landlord-name">
              <span>{{ landlordDisplayName }}</span>
              <em>房东</em>
            </div>
            <p class="response-time">
              <van-icon name="clock-o" size="12" />
              平均{{ house.landlord.responseTime || '1小时' }}内回复
            </p>
          </div>
        </div>
        <van-button 
          v-if="house.status !== 2"
          plain 
          round 
          size="small" 
          class="chat-btn"
          @click="startChat"
        >
          <van-icon name="chat-o" />
          在线咨询
        </van-button>
      </section>

      <!-- 安全提示 -->
      <div class="safety-tips">
        <van-icon name="shield-o" size="12" />
        <span>平台承诺：真实房源 · 押金托管 · 签约保障</span>
      </div>

      <div class="bottom-spacer"></div>
    </div>

    <!-- 底部操作栏 -->
    <div class="bottom-bar">
      <div class="action-btns">
        <div 
          class="action-item" 
          :class="{ active: collected }"
          @click="toggleCollect"
        >
          <van-icon :name="collected ? 'star' : 'star-o'" size="20" />
          <span>{{ collected ? '已收藏' : '收藏' }}</span>
        </div>
        <div class="action-item" @click="callLandlord" v-if="house.landlordId !== userStore.userInfo?.id">
          <van-icon name="phone-o" size="20" />
          <span>电话</span>
        </div>
      </div>
      
      <template v-if="house.status === 2">
        <van-button 
          disabled 
          round 
          class="rented-btn"
          color="#ccc"
        >
          房源已出租
        </van-button>
      </template>
      <template v-else>
        <van-button 
          type="primary" 
          round 
          class="book-btn"
          v-if="house.id && house.landlordId !== userStore.userInfo?.id"
          @click="showAppointmentPopup = true"
        >
          预约看房
        </van-button>
        <van-button 
          type="warning" 
          round 
          class="book-btn"
          v-if="house.id && [2, 3].includes(userStore.userRole) && house.landlordId !== userStore.userInfo?.id"
          @click="router.push(`/agreement/create/${house.id}`)"
        >
          申请签约
        </van-button>
      </template>
    </div>

    <!-- 预约弹窗 -->
    <van-popup 
      v-model:show="showAppointmentPopup" 
      position="bottom" 
      round 
      closeable
      :style="{ height: '75%' }"
      @closed="resetAppointmentForm"
    >
      <div class="appointment-popup">
        <div class="popup-title">预约看房</div>
        
        <!-- Step Indicator -->
        <div class="step-indicator">
          <div class="step-item" :class="{ active: currentStep >= 1 }">1. 选择时间</div>
          <div class="step-line"></div>
          <div class="step-item" :class="{ active: currentStep >= 2 }">2. 联系信息</div>
        </div>

        <div class="popup-body">
          <!-- Step 1: Date & Time -->
          <div v-show="currentStep === 1" class="step-content">
             <div class="section-label">选择日期</div>
             <van-cell 
               :title="appointForm.date ? formatDate(appointForm.date) : '点击选择日期'" 
               is-link 
               arrow-direction="down"
               class="date-selector"
               @click="showCalendar = true"
             />
             
             <div class="section-label">选择时段</div>
             <div class="time-slots-grid">
               <div 
                 v-for="slot in timeSlotColumns"
                 :key="slot.value"
                 class="time-slot-item"
                 :class="{ active: appointForm.timeSlotDisplay === slot.text }"
                 @click="selectTimeSlot(slot)"
               >
                 {{ slot.text }}
                 <van-icon name="success" class="check-icon" v-if="appointForm.timeSlotDisplay === slot.text" />
               </div>
             </div>
          </div>

          <!-- Step 2: Contact Info -->
          <div v-show="currentStep === 2" class="step-content">
             <van-cell-group inset>
               <van-field
                 v-model="appointForm.contactName"
                 label="联系人"
                 placeholder="您的称呼"
                 left-icon="user-o"
               />
               <van-field
                 v-model="appointForm.contactPhone"
                 label="联系电话"
                 placeholder="您的手机号"
                 type="tel"
                 left-icon="phone-o"
               />
               <van-field
                 v-model="appointForm.message"
                 label="留言备注"
                 type="textarea"
                 placeholder="选填：入住人数、特殊要求等"
                 rows="3"
                 autosize
                 left-icon="comment-o"
               />
             </van-cell-group>
             <div class="helper-text">
               <van-icon name="info-o" /> 提交后需等待房东确认，请留意消息通知
             </div>
          </div>
        </div>

        <!-- Fixed Bottom Button -->
        <div class="popup-footer">
          <van-button 
            v-if="currentStep === 1" 
            round 
            block 
            type="primary" 
            :disabled="!canProceedToStep2"
            @click="currentStep = 2"
          >
            下一步
          </van-button>
          <van-button 
            v-else 
            round 
            block 
            type="primary" 
            :loading="submitting"
            @click="onSubmitAppointment"
          >
            确认预约
          </van-button>
        </div>
      </div>
    </van-popup>

    <van-calendar 
      v-model:show="showCalendar" 
      @confirm="onConfirmDate" 
      :min-date="minDate"
      :max-date="maxDate"
      color="#16a085"
    />
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, onBeforeUnmount, computed, reactive, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast, closeToast } from 'vant'
import { getToken } from '@/utils/auth'
import { useUserStore } from '@/stores/user'
import dayjs from 'dayjs'
import { useHouseDetail } from '@/usecases/house/useHouseDetail'

const router = useRouter()
const route = useRoute()

const collected = ref(false)
const collecting = ref(false)
const showNavTitle = ref(false)
const currentImageIndex = ref(0)
const contentRef = ref(null)

const house = ref({})
const facilities = ref([])

// Appointment Logic
const showAppointmentPopup = ref(false)
const showCalendar = ref(false)
const submitting = ref(false)
const currentStep = ref(1)

const minDate = new Date()
const maxDate = new Date(new Date().setDate(new Date().getDate() + 30))

const appointForm = reactive({
  date: '',
  dateParts: [], 
  timeSlotDisplay: '',
  appointStart: '',
  appointEnd: '',
  timeSlotCode: '',
  timeSlotText: '',
  contactName: '',
  contactPhone: '',
  message: ''
})

const userStore = useUserStore()
const {
  fetchHouseDetail,
  fetchFavoriteStatus,
  addToFavorite,
  removeFromFavorite,
  submitAppointment,
  createChatSession
} = useHouseDetail()

const timeSlotColumns = [
  { text: '09:00 - 10:00', value: '09:00-10:00', code: 'AM_09_12', slotText: '上午' },
  { text: '10:00 - 11:00', value: '10:00-11:00', code: 'AM_09_12', slotText: '上午' },
  { text: '11:00 - 12:00', value: '11:00-12:00', code: 'AM_09_12', slotText: '上午' },
  { text: '14:00 - 15:00', value: '14:00-15:00', code: 'PM_14_18', slotText: '下午' },
  { text: '15:00 - 16:00', value: '15:00-16:00', code: 'PM_14_18', slotText: '下午' },
  { text: '16:00 - 17:00', value: '16:00-17:00', code: 'PM_14_18', slotText: '下午' },
  { text: '17:00 - 18:00', value: '17:00-18:00', code: 'PM_14_18', slotText: '下午' }
]

const canProceedToStep2 = computed(() => {
  return appointForm.date && appointForm.timeSlotDisplay
})

// Auto fill when popup opens
watch(() => showAppointmentPopup.value, (val) => {
  if (val) {
    if (userStore.userInfo) {
       // Assuming userStore has this info, otherwise standard fields
       if (!appointForm.contactName && userStore.userInfo.nickname) {
         appointForm.contactName = userStore.userInfo.nickname
       }
       if (!appointForm.contactPhone && userStore.userInfo.mobile) {
         appointForm.contactPhone = userStore.userInfo.mobile
       }
    }
  }
})

const resetAppointmentForm = () => {
  const name = appointForm.contactName;
  const phone = appointForm.contactPhone;
  
  // Reset fields but maybe keep contact info for convenience? 
  // Requirement says "Reset" usually implies clearing specific booking data
  appointForm.date = ''
  appointForm.timeSlotDisplay = ''
  appointForm.message = ''
  currentStep.value = 1
  
  // Restore contact info if it was there
  appointForm.contactName = name 
  appointForm.contactPhone = phone
}

const formatDate = (date) => {
  return dayjs(date).format('YYYY-MM-DD')
}

const onConfirmDate = (date) => {
  // van-calendar returns Date object
  appointForm.date = dayjs(date).format('YYYY-MM-DD')
  showCalendar.value = false
}

const selectTimeSlot = (option) => {
  appointForm.timeSlotDisplay = option.text
  const [start, end] = option.value.split('-')
  appointForm.appointStart = start
  appointForm.appointEnd = end
  appointForm.timeSlotCode = option.code
  appointForm.timeSlotText = option.slotText
}

const onSubmitAppointment = async () => {
  if (!getToken()) {
    showToast('请先登录')
    router.push(`/login?redirect=${route.fullPath}`)
    return
  }
  
  if (!appointForm.contactName) return showToast('请填写联系人')
  if (!appointForm.contactPhone) return showToast('请填写手机号')
  if (!/^1[3-9]\d{9}$/.test(appointForm.contactPhone)) return showToast('手机号格式错误')

  submitting.value = true
  try {
    const payload = {
      houseId: house.value.id,
      appointDate: appointForm.date,
      appointStart: appointForm.appointStart,
      appointEnd: appointForm.appointEnd,
      timeSlotCode: appointForm.timeSlotCode,
      timeSlotText: appointForm.timeSlotText,
      contactName: appointForm.contactName,
      contactPhone: appointForm.contactPhone,
      message: appointForm.message
    }
    
    await submitAppointment(payload)
    showToast('预约成功')
    showAppointmentPopup.value = false
    router.push('/user/appointments') // or wherever MyList is
  } catch (error) {
    console.error(error)
    showToast(error.msg || '预约失败')
  } finally {
    submitting.value = false
  }
}

const allFacilities = [
  { name: '空调', icon: 'iconfont icon-kongtiao' },
  { name: '冰箱', icon: 'iconfont icon-bingxiang' },
  { name: '洗衣机', icon: 'iconfont icon-xiyiji' },
  { name: '热水器', icon: 'iconfont icon-reshuiqi' },
  { name: '宽带', icon: 'iconfont icon-kuandai' },
  { name: '电视', icon: 'iconfont icon-dianshiji' },
  { name: '衣柜', icon: 'iconfont icon-yigui' },
  { name: '床', icon: 'iconfont icon-Bed' },
  { name: '燃气', icon: 'iconfont icon-ranqi' },
  { name: '桌子', icon: 'iconfont icon-zhuozi' },
  { name: '暖气', icon: 'iconfont icon-nuanqi' }
]

onBeforeUnmount(() => {
  closeToast()
})

// 滚动监听：导航栏渐变
const handleScroll = () => {
  showNavTitle.value = window.scrollY > 200
}

const handleAuthError = (error) => {
  const status = error?.response?.status
  if (status === 401 || status === 403) {
    showToast('请先登录')
    router.push(`/login?redirect=${route.fullPath}`)
    return true
  }
  return false
}

onMounted(async () => {
  window.addEventListener('scroll', handleScroll)
  const id = route.params.id
  console.log('House Detail onMounted, id:', id)
  
  if (id) {
    try {
      house.value = await fetchHouseDetail(id)
      
      // 处理配套设施显示状态 (前端特有 UI 逻辑)
      const serverFacilities = house.value.facilities || []
      facilities.value = allFacilities.map(item => ({
        ...item,
        has: serverFacilities.includes(item.name)
      }))

      // 如果已登录，获取收藏状态
      if (getToken()) {
        try {
          collected.value = await fetchFavoriteStatus(id)
        } catch (e) {
          console.error('获取收藏状态失败', e)
          handleAuthError(e)
        }
      }
    } catch (error) {
      console.error('Error fetching house detail:', error)
      showToast('获取房源详情失败')
    }
  }
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})

const onSwipeChange = (index) => {
  currentImageIndex.value = index
}

const toggleCollect = async () => {
  // 1. 未登录检查
  if (!getToken()) {
    showToast('请先登录')
    router.push(`/login?redirect=${route.fullPath}`)
    return
  }

  if (collecting.value) return
  collecting.value = true

  const id = house.value.id
  if (!id) {
    collecting.value = false
    return
  }

  try {
    if (collected.value) {
      // 取消收藏
      await removeFromFavorite(id)
      collected.value = false
      showToast('取消收藏')
    } else {
      // 添加收藏
      await addToFavorite(id)
      collected.value = true
      showToast('已收藏')
    }
  } catch (error) {
    console.error('操作失败', error)
    if (!handleAuthError(error)) {
      showToast('操作失败')
    }
  } finally {
    collecting.value = false
  }
}

const handleShare = () => showToast('分享功能')
const openVR = () => showToast('VR看房')
const openMap = () => showToast('查看地图')
const landlordDisplayName = computed(() => {
  const name = house.value?.landlord?.name
  if (name && name.length > 0) {
    return `${name.slice(0, 1)}房东`
  }
  return '房东'
})
const callLandlord = () => showToast('拨打电话')
const startChat = async () => {
  if (!getToken()) {
    showToast('请先登录')
    router.push(`/login?redirect=${route.fullPath}`)
    return
  }
  
  try {
    const res = await createChatSession({
      landlordId: house.value.landlordId,
      houseId: house.value.id
    })
    
    router.push({
      path: '/message/chat',
      query: {
        sessionId: res.sessionId,
        peerName: landlordDisplayName.value,
        peerAvatar: house.value?.landlord?.avatar
      }
    })
  } catch (error) {
    console.error(error)
    // showToast('发起聊天失败') // error usually handled by interceptor
  }
}
const makeAppointment = () => router.push(`/appointment/create/${house.value.id}`)
</script>

<style lang="scss" scoped>
@import "@/assets/iconfont/iconfont.css";

// ========== Design Tokens (使用全局变量) ==========
$primary: $primary-color;
$primary-light: $primary-color-bg;
$danger: $danger-color;

$text-1: $text-color;
$text-2: $text-color-secondary;
$text-3: $text-color-placeholder;

$bg-page: $background-color;
$bg-card: $background-color-light;
$border: $border-color;

$radius-md: $border-radius-md;
$radius-lg: $border-radius-lg;

// ========== Page ==========
.house-detail-page {
  min-height: 100vh;
  background: $bg-page;
  padding-bottom: calc(70px + env(safe-area-inset-bottom));
}

// ========== NavBar ==========
.nav-bar {
  background: transparent;
  transition: background 0.3s;
  
  :deep(.van-nav-bar__content) {
    background: transparent;
  }
  
  :deep(.van-nav-bar__left),
  :deep(.van-nav-bar__right) {
    .van-icon {
      color: #fff;
      text-shadow: 0 1px 2px rgba(0, 0, 0, 0.3);
    }
  }
  
  &.nav-bar-solid {
    background: $bg-card;
    
    :deep(.van-nav-bar__left),
    :deep(.van-nav-bar__right) {
      .van-icon {
        color: $text-1;
        text-shadow: none;
      }
    }
    
    :deep(.van-nav-bar__title) {
      color: $text-1;
    }
  }
}

// ========== Banner ==========
.banner-section {
  position: relative;
  height: 280px;
  
  .banner-swipe {
    height: 100%;
    
    .swipe-img {
      width: 100%;
      height: 100%;
    }
  }
  
  .banner-indicator {
    position: absolute;
    bottom: 12px;
    right: 12px;
    background: rgba(0, 0, 0, 0.5);
    color: #fff;
    font-size: 11px;
    padding: 3px 8px;
    border-radius: 10px;
  }
  
  .vr-entry {
    position: absolute;
    bottom: 12px;
    left: 12px;
    display: flex;
    align-items: center;
    gap: 4px;
    background: rgba(0, 0, 0, 0.5);
    color: #fff;
    font-size: 11px;
    padding: 5px 10px;
    border-radius: 14px;
    
    &:active {
      background: rgba(0, 0, 0, 0.7);
    }
  }



  .watermark-container {
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
    z-index: 20;
    display: flex;
    flex-direction: column;
    justify-content: space-around;
    overflow: hidden;
    background: rgba(255, 255, 255, 0); 
  }

  .watermark-row {
    display: flex;
    justify-content: space-around;
    width: 120%; /* wider than container to cover rotation edges */
    margin-left: -10%;
  }

  .watermark-item {
    transform: rotate(-30deg);
    color: rgba(0, 0, 0, 0.15);
    border: 2px dashed rgba(0, 0, 0, 0.15);
    border-radius: 4px;
    padding: 4px 12px;
    font-size: 18px;
    font-weight: bold;
    user-select: none;
    white-space: nowrap;
  }
}

// ... existing Content styles ...

.rented-btn {
  flex: 1;
  margin-left: 10px;
  font-weight: bold;
  opacity: 0.8;
}

// ========== Content ==========
.content {
  margin-top: -20px;
  position: relative;
  z-index: 1;
  padding: 0 12px;
}

// ========== Appointment Popup ==========
.appointment-popup {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;

  .popup-title {
    flex-shrink: 0;
    text-align: center;
    font-size: 16px;
    font-weight: bold;
    color: $text-1;
    padding: 16px;
    border-bottom: 1px solid #f5f5f5;
  }
  
  .step-indicator {
    flex-shrink: 0;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 12px 24px;
    background: #f9f9f9;
    
    .step-item {
      font-size: 14px;
      color: #999;
      &.active {
        color: $primary;
        font-weight: bold;
      }
    }
    
    .step-line {
      flex: 1;
      height: 1px;
      background: #e0e0e0;
      margin: 0 16px;
    }
  }

  .popup-body {
    flex: 1;
    overflow-y: auto;
    padding: 16px;
    
    .section-label {
      font-size: 14px;
      color: $text-2;
      margin-bottom: 12px;
      margin-top: 8px;
      &:first-child { margin-top: 0; }
    }
    
    .date-selector {
        border: 1px solid #f0f0f0;
        border-radius: 8px;
        margin-bottom: 20px;
        align-items: center;
    }
    
    .time-slots-grid {
      display: grid;
      grid-template-columns: repeat(2, 1fr);
      gap: 12px;
      
      .time-slot-item {
        background: #f7f8fa;
        padding: 12px;
        border-radius: 8px;
        text-align: center;
        font-size: 13px;
        color: #333;
        border: 1px solid transparent;
        position: relative;
        cursor: pointer;
        
        &.active {
          background: rgba($primary, 0.1);
          color: $primary;
          border-color: $primary;
          font-weight: bold;
        }
        
        .check-icon {
          position: absolute;
          top: 4px;
          right: 4px;
        }
      }
    }
    
    .helper-text {
        margin-top: 20px;
        font-size: 12px;
        color: $text-3;
        text-align: center;
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 4px;
    }
  }
  
  .popup-footer {
    flex-shrink: 0;
    padding: 16px 24px;
    box-shadow: 0 -2px 10px rgba(0,0,0,0.05);
    padding-bottom: calc(16px + env(safe-area-inset-bottom));
  }
}

// ========== Card ==========
.card {
  background: $bg-card;
  border-radius: $radius-lg;
  padding: 16px;
  margin-bottom: 10px;
  
  &:active {
    background: #fafafa;
  }
}

// ========== Main Card ==========
.main-card {
  border-radius: $radius-lg $radius-lg $radius-md $radius-md;
  
  .house-title {
    font-size: 18px;
    font-weight: 700;
    color: $text-1;
    line-height: 1.5;
    margin-bottom: 12px;
  }
  
  .price-row {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    margin-bottom: 12px;
    
    .price {
      em {
        font-size: 26px;
        font-weight: 700;
        font-style: normal;
        color: $danger;
      }
      
      span {
        font-size: 12px;
        color: $text-3;
        margin-left: 2px;
      }
    }
    
    .payment-info {
      font-size: 12px;
      color: $text-2;
      background: $bg-page;
      padding: 4px 10px;
      border-radius: 4px;
    }
  }
  
  .tags {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 16px;
    padding-bottom: 16px;
    border-bottom: 1px solid $border;
    
    span {
      font-size: 11px;
      color: $primary;
      background: $primary-light;
      padding: 4px 10px;
      border-radius: 4px;
    }
  }
  
  .info-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 14px 0;
    
    .info-item {
      display: flex;
      flex-direction: column;
      gap: 4px;
      
      label {
        font-size: 12px;
        color: $text-3;
      }
      
      span {
        font-size: 14px;
        color: $text-1;
        font-weight: 500;
      }
    }
  }
}

// ========== Section Title ==========
.section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
  color: $text-1;
  margin-bottom: 12px;
  
  .title-dot {
    width: 3px;
    height: 14px;
    background: $primary;
    border-radius: 2px;
  }
}

// ========== Location Section ==========
.section-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  
  .section-left {
    flex: 1;
    
    .address {
      font-size: 14px;
      color: $text-1;
      line-height: 1.5;
      margin-bottom: 6px;
    }
    
    .subway-info {
      display: flex;
      align-items: center;
      gap: 4px;
      font-size: 12px;
      color: $primary;
    }
  }
  
  .section-arrow {
    color: #ccc;
    margin-left: 10px;
  }
}

// ========== Facilities ==========
.facility-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px 0;
  
  .facility-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    color: $text-1;
    
    span {
      font-size: 11px;
    }
    
    &.disabled {
      color: #ccc;
      
      span {
        text-decoration: line-through;
      }
    }
  }
}

// ========== Description ==========
.description {
  font-size: 14px;
  color: $text-2;
  line-height: 1.8;
}

// ========== Landlord ==========
.landlord-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  
  .landlord-info {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  
  .landlord-detail {
    .landlord-name {
      display: flex;
      align-items: center;
      gap: 6px;
      margin-bottom: 4px;
      
      span {
        font-size: 15px;
        font-weight: 600;
        color: $text-1;
      }
      
      em {
        font-size: 10px;
        font-style: normal;
        color: #fff;
        background: $text-1;
        padding: 1px 4px;
        border-radius: 2px;
        opacity: 0.7;
      }
    }
    
    .response-time {
      display: flex;
      align-items: center;
      gap: 4px;
      font-size: 12px;
      color: $text-3;
    }
  }
  
  .chat-btn {
    color: $primary;
    border-color: $primary;
    font-size: 12px;
    padding: 0 12px;
    
    .van-icon {
      margin-right: 4px;
    }
  }
}

// ========== Safety Tips ==========
.safety-tips {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 12px;
  font-size: 11px;
  color: $text-3;
}

// ========== Bottom Bar ==========
.bottom-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  padding-bottom: calc(10px + env(safe-area-inset-bottom));
  background: $bg-card;
  box-shadow: 0 -1px 10px rgba(0, 0, 0, 0.05);
  z-index: 100;
  
  .action-btns {
    display: flex;
    gap: 16px;
    
    .action-item {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 2px;
      color: $text-2;
      font-size: 10px;
      
      &.active {
        color: #ff976a;
      }
      
      &:active {
        opacity: 0.7;
      }
    }
  }
  
  .book-btn {
    flex: 1;
    height: 44px;
    font-size: 15px;
    font-weight: 600;
    background: $primary;
    border: none;
  }
}

.bottom-spacer {
  height: 20px;
}

// ========== Appointment Popup ==========
.appointment-popup {
  padding: 20px 16px;
  
  .popup-title {
    font-size: 18px;
    font-weight: bold;
    text-align: center;
    margin-bottom: 20px;
    color: $text-1;
  }
  
  .submit-btn-area {
    margin-top: 24px;
  }
}
</style>
