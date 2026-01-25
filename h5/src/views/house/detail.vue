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
      >
        <van-swipe-item v-for="(img, index) in house.images" :key="index">
          <van-image class="swipe-img" :src="img" fit="cover" />
        </van-swipe-item>
      </van-swipe>
      
      <!-- 自定义指示器 -->
      <div class="banner-indicator">
        <span>{{ currentImageIndex + 1 }} / {{ house.images.length }}</span>
      </div>
      
      <!-- VR看房入口 -->
      <div class="vr-entry" v-if="house.hasVR" @click="openVR">
        <van-icon name="video-o" size="14" />
        <span>VR看房</span>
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
            押{{ house.depositMonths }}付{{ house.paymentCycle }}
          </div>
        </div>

        <div class="tags" v-if="house.tags?.length">
          <span v-for="tag in house.tags" :key="tag">{{ tag }}</span>
        </div>

        <div class="info-grid">
          <div class="info-item">
            <label>户型</label>
            <span>{{ house.roomType }}</span>
          </div>
          <div class="info-item">
            <label>面积</label>
            <span>{{ house.area }}㎡</span>
          </div>
          <div class="info-item">
            <label>楼层</label>
            <span>{{ house.floor }}</span>
          </div>
          <div class="info-item">
            <label>朝向</label>
            <span>{{ house.orientation }}</span>
          </div>
          <div class="info-item">
            <label>入住</label>
            <span>{{ house.checkInDate || '随时' }}</span>
          </div>
          <div class="info-item">
            <label>租期</label>
            <span>{{ house.minLease || '1年起' }}</span>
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
            <van-icon :name="item.icon" size="20" />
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
      <section class="card landlord-card">
        <div class="landlord-info">
          <van-image
            round
            width="48"
            height="48"
            :src="house.landlord?.avatar"
            fit="cover"
          />
          <div class="landlord-detail">
            <div class="landlord-name">
              <span>{{ house.landlord?.name }}</span>
              <em>房东</em>
            </div>
            <p class="response-time">
              <van-icon name="clock-o" size="12" />
              平均{{ house.landlord?.responseTime }}内回复
            </p>
          </div>
        </div>
        <van-button 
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
        <div class="action-item" @click="callLandlord">
          <van-icon name="phone-o" size="20" />
          <span>电话</span>
        </div>
      </div>
      <van-button 
        type="primary" 
        round 
        class="book-btn"
        @click="makeAppointment"
      >
        预约看房
      </van-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast } from 'vant'

const router = useRouter()
const route = useRoute()

const collected = ref(false)
const showNavTitle = ref(false)
const currentImageIndex = ref(0)
const contentRef = ref(null)

const house = ref({
  id: Number(route.query.houseId) || 1,
  title: '万科星园·精装两居 南北通透采光好',
  monthlyRent: 7500,
  depositMonths: 1,
  paymentCycle: 3,
  area: 98,
  roomType: '2室1厅1卫',
  floor: '12/24层',
  orientation: '南北',
  checkInDate: '随时入住',
  minLease: '1年起租',
  address: '北京市朝阳区望京西园四区',
  subway: '14号线望京站 步行约800m',
  hasVR: true,
  tags: ['近地铁', '精装修', '有电梯', '随时看房'],
  description: '房子是精装修，家电家具齐全，拎包入住。小区环境优美，周边配套成熟，购物、餐饮、医疗一应俱全。交通便利，步行10分钟可达地铁站。',
  images: [
    'https://picsum.photos/750/500?random=1',
    'https://picsum.photos/750/500?random=2',
    'https://picsum.photos/750/500?random=3'
  ],
  landlord: {
    name: '李女士',
    avatar: 'https://picsum.photos/100/100?random=10',
    responseTime: '10分钟'
  }
})

const facilities = ref([
  { name: '空调', icon: 'bulb-o', has: true },
  { name: '洗衣机', icon: 'tosend', has: true },
  { name: '冰箱', icon: 'gift-o', has: true },
  { name: '热水器', icon: 'fire-o', has: true },
  { name: 'WiFi', icon: 'wifi-o', has: true },
  { name: '电视', icon: 'tv-o', has: false },
  { name: '衣柜', icon: 'label-o', has: true },
  { name: '燃气灶', icon: 'fire-o', has: true }
])

// 滚动监听：导航栏渐变
const handleScroll = () => {
  showNavTitle.value = window.scrollY > 200
}

onMounted(() => {
  window.addEventListener('scroll', handleScroll)
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})

const onSwipeChange = (index) => {
  currentImageIndex.value = index
}

const toggleCollect = () => {
  collected.value = !collected.value
  showToast(collected.value ? '已收藏' : '取消收藏')
}

const handleShare = () => showToast('分享功能')
const openVR = () => showToast('VR看房')
const openMap = () => showToast('查看地图')
const callLandlord = () => showToast('拨打电话')
const startChat = () => router.push('/chat')
const makeAppointment = () => router.push(`/appointment/create?houseId=${house.value.id}`)
</script>

<style lang="scss" scoped>
// ========== Design Tokens ==========
$primary: #16a085;
$primary-light: #e8f5f2;
$danger: #ff4d4f;

$text-1: #1a1a1a;
$text-2: #666;
$text-3: #999;

$bg-page: #f7f8fa;
$bg-card: #fff;
$border: #eee;

$radius-md: 10px;
$radius-lg: 14px;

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
}

// ========== Content ==========
.content {
  margin-top: -20px;
  position: relative;
  z-index: 1;
  padding: 0 12px;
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
</style>
