<template>
  <div class="my-rent-page">
    <van-nav-bar
      title="我的租住"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多租住中的房子了"
        @load="onLoad"
      >
        <div class="house-card" v-for="item in list" :key="item.id">
          <div class="house-info" @click="toHouseDetail(item.houseId)">
            <van-image
              width="100"
              height="75"
              radius="8"
              :src="item.houseCover || 'https://fastly.jsdelivr.net/npm/@vant/assets/ipad.jpeg'"
              fit="cover"
            />
            <div class="details">
              <h3 class="title">{{ item.houseTitle }}</h3>
              <p class="address"><van-icon name="location-o" /> {{ item.houseAddress || '查看房源详情' }}</p>
              <div class="tags">
                <van-tag type="success">已生效</van-tag>
                <van-tag plain type="primary" class="ml-4">租期至:{{ item.endDate }}</van-tag>
              </div>
            </div>
          </div>

          <div class="action-grid">
            <div class="action-item" @click="toRepair(item)">
              <div class="icon-box repair"><van-icon name="service-o" /></div>
              <span>申请报修</span>
            </div>
            <div class="action-item" @click="toBills(item)">
              <div class="icon-box bill"><van-icon name="bill-o" /></div>
              <span>查看账单</span>
            </div>
            <div class="action-item" @click="toAgreement(item.id)">
              <div class="icon-box agreement"><van-icon name="description-o" /></div>
              <span>租赁合同</span>
            </div>
            <div class="action-item" @click="contactLandlord(item)">
              <div class="icon-box contact"><van-icon name="chat-o" /></div>
              <span>联系房东</span>
            </div>
          </div>
        </div>

        <van-empty
          v-if="finished && list.length === 0"
          image="search"
          description="您当前没有租住中的房子"
        >
          <van-button round type="primary" class="bottom-button" @click="router.push('/house')">
            去租房
          </van-button>
        </van-empty>
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { getMyAgreementPage } from '@/api/agreement'
import { startSession } from '@/api/chat'
import { showToast } from 'vant'

const router = useRouter()
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const page = ref(1)

const onLoad = async () => {
  try {
    const res = await getMyAgreementPage({
      pageNo: page.value,
      pageSize: 10,
      statusList: [3] // 只看“已生效”的房源
    })
    const records = res.data?.records || []
    
    list.value = page.value === 1 ? records : [...list.value, ...records]
    loading.value = false
    
    if (records.length < 10) {
      finished.value = true
    } else {
      page.value++
    }
  } catch (e) {
    loading.value = false
    finished.value = true
  } finally {
    refreshing.value = false
  }
}

const onRefresh = () => {
  page.value = 1
  finished.value = false
  loading.value = true
  onLoad()
}

const toHouseDetail = (id) => router.push(`/house/${id}`)
const toAgreement = (id) => router.push(`/agreement/detail/${id}`)
const toBills = (item) => router.push({
  path: '/bill/list',
  query: {
    agreementId: item.id,
    houseTitle: item.houseTitle || ''
  }
})
const toRepair = (item) => router.push({
  path: '/repair/apply',
  query: {
    agreementId: item.id,
    houseTitle: item.houseTitle || '',
    endDate: item.endDate || ''
  }
})

const contactLandlord = (item) => {
  if (!item.houseId) {
    showToast('房源信息缺失')
    return
  }
  startSession({ houseId: item.houseId })
    .then((res) => {
      const sessionId = res?.data?.sessionId
      if (!sessionId) {
        showToast('创建会话失败')
        return
      }
      router.push({
        path: '/message/chat',
        query: { sessionId }
      })
    })
    .catch(() => {
      showToast('发起会话失败')
    })
}
</script>

<style lang="scss" scoped>
.my-rent-page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 20px;
}

.house-card {
  margin: 12px;
  background: #fff;
  border-radius: 12px;
  padding: 16px;
  box-shadow: 0 2px 10px rgba(0,0,0,0.03);

  .house-info {
    display: flex;
    gap: 12px;
    margin-bottom: 20px;
    &:active { opacity: 0.8; }

    .details {
      flex: 1;
      .title { font-size: 16px; font-weight: bold; margin-bottom: 6px; color: #333; }
      .address { font-size: 12px; color: #999; margin-bottom: 8px; display: flex; align-items: center; gap: 2px; }
      .tags { display: flex; gap: 4px; }
    }
  }

  .action-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    border-top: 1px solid #f5f5f5;
    padding-top: 16px;

    .action-item {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 8px;
      &:active { opacity: 0.6; }

      .icon-box {
        width: 40px;
        height: 40px;
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 20px;
        &.repair { background: #fff0f0; color: #ff4d4f; }
        &.bill { background: #fffbe6; color: #faad14; }
        &.agreement { background: #e6f7ff; color: #1890ff; }
        &.contact { background: #f6ffed; color: #52c41a; }
      }

      span { font-size: 11px; color: #666; }
    }
  }
}

.ml-4 { margin-left: 4px; }
.bottom-button { width: 160px; margin-top: 10px; }
</style>
