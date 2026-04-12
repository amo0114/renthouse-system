<template>
  <div class="house-detail-page">
    <!-- 失败态顶部导航 -->
    <van-nav-bar
      v-if="!loading && loadError"
      title="房源详情"
      left-arrow
      @click-left="router.back()"
      :border="false"
    />

    <!-- 英雄区：轮播图 + 渐变遮罩 + 浮层按钮 -->
    <div class="hero-section" v-if="!loadError">
      <van-skeleton-image v-if="loading" style="width: 100%; height: 100%;" />
      <van-swipe
        v-else-if="house.images && house.images.length > 0"
        class="hero-swipe"
        :autoplay="4000"
        @change="onSwipeChange"
      >
        <van-swipe-item v-for="(img, index) in house.images" :key="index">
          <van-image class="swipe-img" :src="img" fit="cover" lazy-load />
        </van-swipe-item>
      </van-swipe>
      <div v-else class="hero-empty">
        <van-icon name="photo-o" size="48" color="#ccc" />
        <p>暂无房源图片</p>
      </div>

      <!-- 渐变遮罩 -->
      <div class="hero-gradient-top"></div>
      <div class="hero-gradient-bottom"></div>

      <!-- 浮层按钮 -->
      <div class="hero-actions">
        <button type="button" class="hero-btn" @click="router.back()" aria-label="返回">
          <van-icon name="arrow-left" size="18" />
        </button>
        <div class="hero-actions-right">
          <button type="button" class="hero-btn" @click="toggleCollect" :aria-label="collected ? '取消收藏' : '收藏'">
            <van-icon :name="collected ? 'star' : 'star-o'" size="18" :color="collected ? '#ff976a' : '#fff'" />
          </button>
          <button type="button" class="hero-btn" v-if="!loading" @click="handleShare" aria-label="分享">
            <van-icon name="share-o" size="18" />
          </button>
        </div>
      </div>

      <!-- 图片指示器 -->
      <div class="hero-indicator" v-if="!loading && house.images && house.images.length > 0">
        <span>{{ currentImageIndex + 1 }} / {{ house.images.length }}</span>
      </div>

      <!-- 已租水印 -->
      <div class="watermark-container" v-if="!loading && house.status === 2" aria-hidden="true">
        <div class="watermark-row" v-for="i in 5" :key="i">
           <div class="watermark-item" v-for="j in 5" :key="j">已出租</div>
        </div>
      </div>
    </div>

    <!-- 悬浮信息卡 -->
    <div class="hero-card" v-if="!loading && !loadError">
      <h1 class="hero-title">{{ house.title }}</h1>

      <div class="hero-meta">
        <span class="rent-type-tag" v-if="house.rentTypeLabel">{{ house.rentTypeLabel }}</span>
        <span class="house-type-tag" v-if="house.houseTypeLabel">{{ house.houseTypeLabel }}</span>
        <span class="pay-tag">{{ house.payMethodLabel }}</span>
      </div>

      <div class="hero-price-block">
        <div class="price-main">
          <em>{{ house.monthlyRent }}</em>
          <span>元/月</span>
        </div>
        <div class="price-deposit" v-if="house.deposit">
          押金 {{ house.deposit }}元
        </div>
      </div>

      <div class="hero-tags" v-if="house.tags?.length">
        <span v-for="tag in house.tags.slice(0, 4)" :key="tag">{{ tag }}</span>
      </div>

      <div class="hero-core-info">
        <div class="core-item">
          <span class="core-value">{{ house.roomTypeStr }}</span>
          <span class="core-label">户型</span>
        </div>
        <div class="core-item">
          <span class="core-value">{{ house.area }}<small>㎡</small></span>
          <span class="core-label">面积</span>
        </div>
        <div class="core-item">
          <span class="core-value">{{ house.orientationLabel }}</span>
          <span class="core-label">朝向</span>
        </div>
      </div>
    </div>

    <!-- 加载失败状态 -->
    <div class="error-state" v-if="!loading && loadError">
      <van-empty image="error" description="房源信息加载失败">
        <van-button round type="primary" class="bottom-button" @click="retryLoad">
          重新加载
        </van-button>
      </van-empty>
    </div>

    <!-- 主内容区 -->
    <div class="content" ref="contentRef" v-if="!loadError && house.id">
      <van-skeleton :loading="loading" :row="8" title>

      <!-- 租赁条款区 -->
      <section class="card lease-card">
        <h3 class="section-title">
          <i class="title-dot"></i>
          租赁条款
        </h3>
        <div class="lease-grid">
          <div class="lease-item">
            <van-icon name="clock-o" size="18" class="lease-icon" />
            <div class="lease-content">
              <span class="lease-value">{{ house.checkInTime || '随时入住' }}</span>
              <span class="lease-label">入住时间</span>
            </div>
          </div>
          <div class="lease-item">
            <van-icon name="calendar-o" size="18" class="lease-icon" />
            <div class="lease-content">
              <span class="lease-value">{{ house.minLease ? house.minLease + '个月起' : '不限' }}</span>
              <span class="lease-label">租期</span>
            </div>
          </div>
          <div class="lease-item">
            <van-icon name="gold-coin-o" size="18" class="lease-icon" />
            <div class="lease-content">
              <span class="lease-value">{{ house.deposit ? house.deposit + '元' : '面议' }}</span>
              <span class="lease-label">押金</span>
            </div>
          </div>
          <div class="lease-item">
            <van-icon name="wap-home-o" size="18" class="lease-icon" />
            <div class="lease-content">
              <span class="lease-value">{{ house.floorStr || '暂无' }}</span>
              <span class="lease-label">楼层</span>
            </div>
          </div>
          <div class="lease-item" v-if="house.decorationLabel">
            <van-icon name="brush-o" size="18" class="lease-icon" />
            <div class="lease-content">
              <span class="lease-value">{{ house.decorationLabel }}</span>
              <span class="lease-label">装修</span>
            </div>
          </div>
          <div class="lease-item" v-if="house.buildYear">
            <van-icon name="tosend" size="18" class="lease-icon" />
            <div class="lease-content">
              <span class="lease-value">{{ house.buildYear }}年</span>
              <span class="lease-label">建造年份</span>
            </div>
          </div>
        </div>
      </section>

      <!-- 位置信息 -->
      <section class="card location-card" @click="openMap" role="button" aria-label="查看地图位置">
        <h3 class="section-title">
          <i class="title-dot"></i>
          位置周边
        </h3>
        <div class="location-map-mock">
          <div class="map-marker-center">
            <van-icon name="location" size="24" color="#ff976a" />
          </div>
          <div class="map-overlay-info">
             <p class="address-text">{{ house.address }}</p>
             <span class="go-map-btn">查看地图 <van-icon name="arrow" size="10" /></span>
          </div>
        </div>
        <div class="traffic-tags" v-if="house.subwayStation || house.district">
          <div class="traffic-tag" v-if="house.subwayStation">
            <van-icon name="guide-o" size="14" />
            距{{ house.subwayStation }}地铁站约{{ house.subwayDistance }}米
          </div>
          <div class="traffic-tag" v-if="house.district">
            <van-icon name="location-o" size="14" />
            {{ house.city }}{{ house.district }}
          </div>
        </div>
      </section>

      <!-- 房屋配置 -->
      <section class="card" v-if="availableFacilities.length > 0">
        <h3 class="section-title">
          <i class="title-dot"></i>
          房屋配置
        </h3>
        <div class="facility-grid">
          <div
            v-for="item in availableFacilities"
            :key="item.name"
            class="facility-item"
          >
            <span :class="item.icon" style="font-size: 22px;"></span>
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
        <div class="landlord-header">
          <div class="landlord-info">
            <van-image
              round
              width="52"
              height="52"
              :src="house.landlord.avatar"
              fit="cover"
            />
            <div class="landlord-detail">
              <div class="landlord-name">
                <span>{{ landlordDisplayName }}</span>
                <van-tag type="primary" plain size="small" class="verify-tag">
                  <van-icon name="passed" /> 实名认证
                </van-tag>
              </div>
              <div class="landlord-stats">
                <span>近30天活跃</span><span class="divider">|</span><span>通常1小时内回复</span>
              </div>
            </div>
          </div>
          <van-button
            v-if="house.status !== 2"
            round
            size="small"
            class="chat-btn"
            @click="startChat"
          >
            <van-icon name="chat-o" />
            在线咨询
          </van-button>
        </div>
      </section>

      <!-- 安全提示 -->
      <div class="safety-tips">
        <van-icon name="shield-o" size="12" />
        <span>平台承诺：真实房源 · 押金托管 · 签约保障</span>
      </div>

      <div class="bottom-spacer"></div>
      </van-skeleton>
    </div>

    <!-- 底部操作栏 -->
    <div class="bottom-bar" v-if="!loadError && house.id">
      <div class="bottom-secondary">
        <button
          type="button"
          class="bottom-icon-btn"
          :class="{ active: collected }"
          @click="toggleCollect"
          :aria-label="collected ? '取消收藏' : '收藏'"
        >
          <van-icon :name="collected ? 'star' : 'star-o'" size="22" :color="collected ? '#ff976a' : '#666'" />
          <span>{{ collected ? '已收藏' : '收藏' }}</span>
        </button>
        <button
          type="button"
          class="bottom-icon-btn"
          @click="callLandlord"
          v-if="house.landlordId !== userStore.userInfo?.id"
          aria-label="拨打电话"
        >
          <van-icon name="phone-o" size="22" color="#666" />
          <span>电话</span>
        </button>
      </div>

      <van-button
        v-if="house.status === 2"
        disabled
        round
        class="primary-btn"
        color="#ccc"
      >
        房源已出租
      </van-button>
      <van-button
        v-else-if="house.id && house.landlordId !== userStore.userInfo?.id"
        type="primary"
        round
        class="primary-btn"
        @click="showAppointmentPopup = true"
      >
        预约看房
      </van-button>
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
const currentImageIndex = ref(0)
const contentRef = ref(null)
const loading = ref(true)
const loadError = ref(false)

const house = ref({})

// 计算已有设施列表
const availableFacilities = computed(() => {
  const serverFacilities = house.value.facilities || []
  return allFacilities.filter(item => serverFacilities.includes(item.name))
})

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

const handleAuthError = (error) => {
  const status = error?.response?.status
  if (status === 401 || status === 403) {
    showToast('请先登录')
    router.push(`/login?redirect=${route.fullPath}`)
    return true
  }
  return false
}

const loadHouseDetail = async () => {
  const id = route.params.id
  if (!id) return

  loading.value = true
  loadError.value = false
  try {
    house.value = await fetchHouseDetail(id)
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
    loadError.value = true
  } finally {
    loading.value = false
  }
}

const retryLoad = () => {
  loadHouseDetail()
}

onMounted(() => {
  loadHouseDetail()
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

const handleShare = async () => {
  const shareData = {
    title: house.value.title || '品质好房推荐',
    text: `我在寻找租房，看中了这套：${house.value.title}，租金只要 ${house.value.monthlyRent} 元/月！`,
    url: window.location.href,
  }

  // 1. Try Web Share API (Mobile Browsers)
  if (navigator.share && typeof navigator.share === 'function') {
    try {
      await navigator.share(shareData)
      return
    } catch (err) {
      if (err.name === 'AbortError') return
      console.warn('Web Share failed, falling back to clipboard', err)
    }
  }

  // 2. Fallback: Clipboard API (Modern Secure Contexts)
  const copyText = `${shareData.text} \n查看详情: ${shareData.url}`

  if (navigator.clipboard && window.isSecureContext) {
    try {
      await navigator.clipboard.writeText(copyText)
      showToast('链接已复制到剪贴板')
      return
    } catch (err) {
      console.warn('Clipboard API failed', err)
    }
  }

  // 3. Ultimate Fallback: execCommand('copy') (Legacy/Non-secure Contexts)
  try {
    const textArea = document.createElement('textarea')
    textArea.value = copyText
    // Prevent scrolling to bottom
    textArea.style.top = '0'
    textArea.style.left = '0'
    textArea.style.position = 'fixed'
    textArea.style.opacity = '0'
    document.body.appendChild(textArea)
    textArea.focus()
    textArea.select()
    const successful = document.execCommand('copy')
    document.body.removeChild(textArea)
    if (successful) {
      showToast('链接已复制到剪贴板')
    } else {
      throw new Error('execCommand copy failed')
    }
  } catch (err) {
    console.error('Final fallback failed', err)
    showToast('分享失败，请手动复制链接')
  }
}
const openMap = () => {
  const { longitude, latitude, title, address } = house.value
  if (longitude && latitude) {
    const name = encodeURIComponent(title || address || '目的地')
    window.location.href = `https://uri.amap.com/navigation?to=${longitude},${latitude},${name}&mode=car&src=mypage&callnative=0`
  } else {
    showToast('暂无位置坐标信息')
  }
}
const landlordDisplayName = computed(() => {
  const name = house.value?.landlord?.name
  if (name && name.length > 0) {
    return `${name.slice(0, 1)}房东`
  }
  return '房东'
})
const callLandlord = () => {
  if (house.value?.landlord?.mobile) {
    window.location.href = `tel:${house.value.landlord.mobile}`
  } else {
    showToast('房东未提供联系电话')
  }
}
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

// ========== Design Tokens ==========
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

// ========== Hero Section ==========
.hero-section {
  position: relative;
  height: 300px;

  .hero-swipe {
    height: 100%;

    .swipe-img {
      width: 100%;
      height: 100%;
    }
  }

  .hero-empty {
    width: 100%;
    height: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    background: #f7f8fa;
    color: $text-3;
    font-size: 14px;
    gap: 12px;
  }

  // 渐变遮罩
  .hero-gradient-top {
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 80px;
    background: linear-gradient(to bottom, rgba(0,0,0,0.5), transparent);
    pointer-events: none;
    z-index: 10;
  }

  .hero-gradient-bottom {
    position: absolute;
    bottom: 0;
    left: 0;
    right: 0;
    height: 100px;
    background: linear-gradient(to top, rgba(0,0,0,0.4), transparent);
    pointer-events: none;
    z-index: 10;
  }
}

// 浮层按钮
.hero-actions {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 12px 16px;
  padding-top: calc(12px + env(safe-area-inset-top));
  z-index: 20;

  .hero-btn {
    width: 36px;
    height: 36px;
    border-radius: 50%;
    background: rgba(0, 0, 0, 0.35);
    border: none;
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    backdrop-filter: blur(4px);
    cursor: pointer;

    &:active {
      background: rgba(0, 0, 0, 0.5);
    }
  }

  .hero-actions-right {
    display: flex;
    gap: 8px;
  }
}

// 图片指示器
.hero-indicator {
  position: absolute;
  bottom: 16px;
  right: 16px;
  background: rgba(0, 0, 0, 0.5);
  color: #fff;
  font-size: 11px;
  padding: 4px 10px;
  border-radius: 12px;
  z-index: 15;
}

// 水印
.watermark-container {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: 25;
  display: flex;
  flex-direction: column;
  justify-content: space-around;
  overflow: hidden;
}

.watermark-row {
  display: flex;
  justify-content: space-around;
  width: 120%;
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

// ========== Hero Card (悬浮信息卡) ==========
.hero-card {
  margin: -24px 12px 12px;
  background: $bg-card;
  border-radius: $radius-lg;
  padding: 16px;
  position: relative;
  z-index: 30;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);

  .hero-title {
    font-size: 20px;
    font-weight: 700;
    color: $text-1;
    line-height: 1.5;
    margin: 4px 0 12px 0;
  }

  .hero-price-block {
    display: flex;
    align-items: baseline;
    gap: 12px;
    margin-bottom: 16px;
    padding-bottom: 16px;
    border-bottom: 1px solid $border;

    .price-main {
      em {
        font-size: 28px;
        font-weight: 700;
        font-style: normal;
        color: $danger;
      }
      span {
        font-size: 13px;
        color: $text-3;
        margin-left: 2px;
      }
    }

    .price-deposit {
      font-size: 12px;
      color: $text-2;
      background: $bg-page;
      padding: 4px 10px;
      border-radius: 4px;
    }
  }

  .hero-meta {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-bottom: 10px;

    .rent-type-tag,
    .house-type-tag,
    .pay-tag {
      font-size: 11px;
      padding: 3px 8px;
      border-radius: 4px;
    }

    .rent-type-tag {
      background: rgba($danger, 0.1);
      color: $danger;
    }

    .house-type-tag {
      background: rgba($primary, 0.1);
      color: $primary;
    }

    .pay-tag {
      background: $bg-page;
      color: $text-2;
    }
  }

  .hero-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin-bottom: 12px;

    span {
      font-size: 11px;
      color: $primary;
      background: $primary-light;
      padding: 3px 8px;
      border-radius: 4px;
    }
  }

  .hero-core-info {
    display: flex;
    justify-content: space-around;

    .core-item {
      text-align: center;

      .core-value {
        display: block;
        font-size: 16px;
        font-weight: 600;
        color: $text-1;

        small {
          font-size: 12px;
          font-weight: 400;
        }
      }

      .core-label {
        display: block;
        font-size: 11px;
        color: $text-3;
        margin-top: 2px;
      }
    }
  }
}

// ========== Content ==========
.content {
  padding: 0 12px;
}

// ========== Card ==========
.card {
  background: $bg-card;
  border-radius: $radius-lg;
  padding: 16px;
  margin-bottom: 10px;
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

// ========== Lease Card ==========
.lease-card {
  .lease-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 16px 12px;

    @media (min-width: 600px) {
      grid-template-columns: repeat(3, 1fr);
    }
  }

  .lease-item {
    display: flex;
    align-items: center;
    gap: 8px;

    .lease-icon {
      color: $primary;
      flex-shrink: 0;
    }

    .lease-content {
      min-width: 0;

      .lease-value {
        display: block;
        font-size: 14px;
        font-weight: 500;
        color: $text-1;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }

      .lease-label {
        display: block;
        font-size: 11px;
        color: $text-3;
      }
    }
  }
}

// ========== Location Card ==========
.location-card {
  cursor: pointer;

  .location-map-mock {
    position: relative;
    height: 120px;
    background: #f0f2f5 url('data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100" viewBox="0 0 100 100"><path d="M0 0 L100 100 M100 0 L0 100" stroke="%23e8ebf2" stroke-width="1"/></svg>') repeat;
    border-radius: 8px;
    margin-bottom: 12px;
    overflow: hidden;
    display: flex;
    justify-content: center;
    align-items: center;

    .map-marker-center {
      z-index: 2;
      animation: bounce 2s infinite ease-in-out;
    }

    .map-overlay-info {
      position: absolute;
      bottom: 0;
      left: 0;
      right: 0;
      background: linear-gradient(to top, rgba(255,255,255,1), rgba(255,255,255,0));
      padding: 20px 12px 10px;
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
      z-index: 3;

      .address-text {
        font-size: 14px;
        color: $text-1;
        font-weight: 500;
        margin: 0;
        flex: 1;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }

      .go-map-btn {
        font-size: 12px;
        color: $primary;
        display: flex;
        align-items: center;
        gap: 2px;
        margin-left: 12px;
      }
    }
  }

  @keyframes bounce {
    0%, 100% { transform: translateY(0); }
    50% { transform: translateY(-5px); }
  }

  .traffic-tags {
    display: flex;
    flex-direction: column;
    gap: 8px;

    .traffic-tag {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      font-size: 13px;
      color: $text-2;
      background: $bg-page;
      padding: 6px 12px;
      border-radius: 6px;

      .van-icon {
        color: $primary;
      }
    }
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
    color: $primary;

    span {
      font-size: 11px;
      color: $text-2;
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
  .landlord-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .landlord-info {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .landlord-detail {
    display: flex;
    flex-direction: column;
    gap: 4px;

    .landlord-name {
      display: flex;
      align-items: center;
      gap: 6px;

      span {
        font-size: 16px;
        font-weight: 600;
        color: $text-1;
      }

      .verify-tag {
        font-size: 10px;
        padding: 0 4px;
        .van-icon {
          margin-right: 2px;
        }
      }
    }

    .landlord-stats {
      font-size: 11px;
      color: $text-3;
      display: flex;
      align-items: center;

      .divider {
        margin: 0 6px;
        color: #eee;
      }
    }
  }

  .chat-btn {
    color: $primary;
    border-color: $primary;
    font-size: 12px;
    padding: 0 14px;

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
  box-shadow: 0 -2px 12px rgba(0, 0, 0, 0.06);
  z-index: 100;

  .bottom-secondary {
    display: flex;
    gap: 12px;
  }

  .bottom-icon-btn {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    background: none;
    border: none;
    padding: 4px 8px;
    cursor: pointer;

    span {
      font-size: 10px;
      color: $text-2;
    }

    &.active span {
      color: #ff976a;
    }
  }

  .primary-btn {
    flex: 1;
    height: 46px;
    font-size: 16px;
    font-weight: 600;
    background: $primary;
    border: none;
  }
}

.bottom-spacer {
  height: 20px;
}

// ========== Error State ==========
.error-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px 20px;
  text-align: center;
  min-height: 400px;

  .bottom-button {
    width: 160px;
    height: 40px;
  }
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
</style>
