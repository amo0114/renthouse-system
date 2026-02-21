<template>
  <div class="repair-list-page">
    <van-nav-bar
      title="报修管理"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <van-tabs v-model:active="activeTab" sticky offset-top="46" @change="onTabChange">
      <van-tab title="全部" name="all" />
      <van-tab title="待处理" name="0" />
      <van-tab title="处理中" name="1" />
      <van-tab title="已完成" name="2" />
      <van-tab title="已拒绝" name="4" />
    </van-tabs>

    <div class="list-container">
      <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
        <van-list
          v-if="userInfoReady"
          v-model:loading="loading"
          :finished="finished"
          finished-text="没有更多了"
          @load="onLoad"
        >
          <div class="repair-card" v-for="item in list" :key="item.id">
            <div class="card-header">
              <span class="order-no">单号：{{ item.orderNo }}</span>
              <van-tag :type="getStatusType(item.status)">{{ getStatusText(item.status) }}</van-tag>
            </div>
            
            <div class="card-body">
              <h3 class="title">{{ item.title }}</h3>
              <p class="house"><van-icon name="wap-home-o" /> {{ item.houseTitle }}</p>
              <p class="time"><van-icon name="clock-o" /> 报修时间：{{ formatDate(item.createTime) }}</p>
              <div class="content-text">{{ item.content }}</div>
            </div>

            <div class="card-footer">
              <!-- 租客操作 -->
              <template v-if="!isLandlordView">
                <van-button v-if="isStatus(item.status, 0) || isStatus(item.status, 1)" size="small" plain @click="onCancel(item.id)">取消报修</van-button>
                <van-button v-if="isStatus(item.status, 2) && !item.score" size="small" type="primary" @click="openScore(item)">评价</van-button>
              </template>

              <!-- 房东操作 -->
              <template v-else>
                <van-button v-if="isStatus(item.status, 0)" size="small" type="primary" @click="onHandle(item.id)">受理</van-button>
                <van-button v-if="isStatus(item.status, 0)" size="small" type="danger" plain @click="openReject(item)">拒绝</van-button>
                <van-button v-if="isStatus(item.status, 1)" size="small" type="success" @click="openComplete(item)">完成处理</van-button>
              </template>
              <van-button size="small" plain @click="openDetail(item)">详情</van-button>
            </div>
          </div>
        </van-list>
      </van-pull-refresh>
    </div>

    <!-- 租客端浮动按钮 -->
    <div class="fab-button" v-if="!isLandlordView" @click="router.push('/repair/apply')">
      <van-icon name="plus" />
      <span>发起报修</span>
    </div>

    <!-- 评价弹窗 -->
    <van-dialog v-model:show="showScore" title="服务评价" show-cancel-button @confirm="submitScore">
      <div class="score-box">
        <p>请为本次维修服务打分：</p>
        <van-rate v-model="scoreValue" :size="25" color="#ffd21e" void-icon="star" void-color="#eee" />
      </div>
    </van-dialog>

    <!-- 房东完成处理弹窗 -->
    <van-dialog v-model:show="showComplete" title="确认完成" show-cancel-button @confirm="submitComplete">
      <div class="complete-form">
        <van-field v-model="completeForm.cost" label="维修费用" type="number" placeholder="请输入费用金额" required />
        <van-cell title="费用承担方">
          <template #right-icon>
              <van-radio-group v-model="completeForm.costBearer" direction="horizontal">
                <van-radio :name="1">房东</van-radio>
                <van-radio :name="2">租客</van-radio>
                <van-radio :name="3">共同</van-radio>
              </van-radio-group>
            </template>
          </van-cell>
        <van-field v-model="completeForm.handleRemark" label="处理备注" type="textarea" rows="2" placeholder="请输入维修处理说明" />
      </div>
    </van-dialog>

    <!-- 房东拒绝报修弹窗 -->
    <van-dialog v-model:show="showReject" title="拒绝报修" show-cancel-button @confirm="submitReject">
      <div class="complete-form">
        <van-field
          v-model="rejectForm.rejectReason"
          label="拒绝原因"
          type="textarea"
          rows="3"
          maxlength="200"
          show-word-limit
          placeholder="请输入拒绝原因"
          required
        />
      </div>
    </van-dialog>

    <!-- 报修详情 -->
    <van-popup v-model:show="showDetail" position="bottom" round>
      <div class="detail-panel" v-if="currentOrder">
        <div class="detail-title">报修详情</div>
        <div class="detail-row"><span>工单号</span><span>{{ currentOrder.orderNo || '-' }}</span></div>
        <div class="detail-row"><span>状态</span><span>{{ getStatusText(currentOrder.status) }}</span></div>
        <div class="detail-row"><span>报修时间</span><span>{{ formatDate(currentOrder.createTime) }}</span></div>
        <div class="detail-row"><span>房源</span><span>{{ currentOrder.houseTitle || '-' }}</span></div>
        <div class="detail-row"><span>联系电话</span><span>{{ currentOrder.contactPhone || '-' }}</span></div>
        <div class="detail-row"><span>上门时间</span><span>{{ currentOrder.availableTime || '-' }}</span></div>
        <div class="detail-row"><span>报修标题</span><span>{{ currentOrder.title || '-' }}</span></div>
        <div class="detail-row"><span>报修类型</span><span>{{ currentOrder.typeName || '-' }}</span></div>
        <div class="detail-content">{{ currentOrder.content || '-' }}</div>
        <div v-if="detailImages.length" class="detail-images">
          <van-image
            v-for="(img, idx) in detailImages"
            :key="idx"
            :src="img"
            width="72"
            height="72"
            fit="cover"
            radius="8"
            :preview-src-list="detailImages"
          />
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, onMounted, reactive, computed, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { getMyRepairPage, getLandlordRepairPage, handleRepair, completeRepair, rejectRepair, scoreRepair, cancelRepair } from '@/api/repair'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const isLandlordRole = computed(() => userStore.isLandlord)
const viewMode = computed(() => (route.query.view === 'landlord' ? 'landlord' : 'my'))
const isLandlordView = computed(() => viewMode.value === 'landlord')
const userInfoReady = ref(false)

const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const activeTab = ref('all')
const pageNo = ref(1)

// 评价相关
const showScore = ref(false)
const scoreValue = ref(5)
const currentOrder = ref(null)
const showDetail = ref(false)

// 房东处理相关
const showComplete = ref(false)
const completeForm = reactive({
  cost: '',
  costBearer: 1,
  handleRemark: ''
})
const showReject = ref(false)
const rejectForm = reactive({
  rejectReason: ''
})

const ensureViewPermission = async () => {
  if (viewMode.value === 'landlord' && !isLandlordRole.value) {
    showToast('当前账号不是房东，已切换到我的报修')
    await router.replace('/repair/list?view=my')
  }
}

onMounted(async () => {
  try {
    if (userStore.isLogin) {
      await userStore.getUserInfo()
    }
  } catch (error) {
    // Ignore user info refresh error and fallback to cached auth info.
  } finally {
    userInfoReady.value = true
    await ensureViewPermission()
    onRefresh()
  }
})

watch(
  () => route.query.view,
  async () => {
    if (!userInfoReady.value) return
    await ensureViewPermission()
    onRefresh()
  }
)

const onTabChange = () => {
  onRefresh()
}

const onLoad = async () => {
  if (!userInfoReady.value) {
    loading.value = false
    refreshing.value = false
    return
  }
  try {
    const params = {
      pageNo: pageNo.value,
      pageSize: 10,
    }
    if (activeTab.value !== 'all') {
      params.status = Number(activeTab.value)
    }
    const api = isLandlordView.value ? getLandlordRepairPage : getMyRepairPage
    const res = await api(params)
    const records = res.data?.records || []
    
    list.value = pageNo.value === 1 ? records : [...list.value, ...records]
    loading.value = false
    
    if (records.length < 10) {
      finished.value = true
    } else {
      pageNo.value++
    }
  } catch (error) {
    loading.value = false
    finished.value = true
  } finally {
    refreshing.value = false
  }
}

const onRefresh = () => {
  pageNo.value = 1
  finished.value = false
  loading.value = true
  onLoad()
}

const getStatusText = (status) => {
  const code = normalizeStatusCode(status)
  if (code !== null) return statusMap[code]?.text || '未知'
  if (typeof status === 'string') return status
  return '未知'
}

const getStatusType = (status) => {
  const code = normalizeStatusCode(status)
  return statusMap[code]?.type || 'default'
}

const formatDate = (val) => val ? val.replace('T', ' ').slice(0, 16) : '-'

const statusMap = {
  0: { text: '待处理', type: 'warning' },
  1: { text: '处理中', type: 'primary' },
  2: { text: '已完成', type: 'success' },
  3: { text: '已取消', type: 'default' },
  4: { text: '已拒绝', type: 'danger' }
}

const statusNameMap = {
  '待处理': 0,
  '处理中': 1,
  '已完成': 2,
  '已取消': 3,
  '已拒绝': 4
}

const normalizeStatusCode = (status) => {
  if (typeof status === 'number') return status
  if (typeof status === 'string') {
    if (/^\d+$/.test(status)) return Number(status)
    if (statusNameMap[status] !== undefined) return statusNameMap[status]
  }
  return null
}

const isStatus = (status, code) => normalizeStatusCode(status) === code
const detailImages = computed(() => (currentOrder.value?.images || '').split(',').map(s => s.trim()).filter(Boolean))

// 租客操作
const onCancel = (id) => {
  showConfirmDialog({ title: '提示', message: '确定要取消报修吗？' }).then(async () => {
    await cancelRepair(id)
    showToast('已取消')
    onRefresh()
  })
}

const openScore = (item) => {
  currentOrder.value = item
  scoreValue.value = 5
  showScore.value = true
}

const submitScore = async () => {
  await scoreRepair(currentOrder.value.id, scoreValue.value)
  showToast('感谢评价')
  onRefresh()
}

// 房东操作
const onHandle = async (id) => {
  await handleRepair(id)
  showToast('已受理')
  onRefresh()
}

const openComplete = (item) => {
  currentOrder.value = item
  completeForm.cost = ''
  completeForm.costBearer = 1
  completeForm.handleRemark = ''
  showComplete.value = true
}

const openReject = (item) => {
  currentOrder.value = item
  rejectForm.rejectReason = ''
  showReject.value = true
}

const openDetail = (item) => {
  currentOrder.value = item
  showDetail.value = true
}

const submitComplete = async () => {
  if (completeForm.cost === '' || completeForm.cost === null) {
    showToast('请输入维修费用')
    return
  }
  if (Number(completeForm.cost) < 0) {
    showToast('维修费用不能为负数')
    return
  }
  await completeRepair(currentOrder.value.id, { ...completeForm })
  showToast('处理完成')
  onRefresh()
}

const submitReject = async () => {
  if (!rejectForm.rejectReason || rejectForm.rejectReason.trim() === '') {
    showToast('请输入拒绝原因')
    return
  }
  await rejectRepair(currentOrder.value.id, { ...rejectForm })
  showToast('已拒绝')
  onRefresh()
}
</script>

<style lang="scss" scoped>
.repair-list-page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 50px;
}

.repair-card {
  background: #fff;
  margin: 12px;
  padding: 16px;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.04);

  .card-header {
    display: flex;
    justify-content: space-between;
    margin-bottom: 12px;
    .order-no { font-size: 12px; color: #999; }
  }

  .card-body {
    .title { font-size: 16px; font-weight: bold; margin-bottom: 8px; color: #333; }
    .house, .time { font-size: 13px; color: #666; margin-bottom: 4px; display: flex; align-items: center; gap: 4px; }
    .content-text { font-size: 14px; color: #444; background: #f9f9f9; padding: 10px; border-radius: 6px; margin-top: 10px; }
  }

  .card-footer {
    margin-top: 16px;
    padding-top: 12px;
    border-top: 1px solid #f5f5f5;
    display: flex;
    justify-content: flex-end;
    gap: 10px;
  }
}

.fab-button {
  position: fixed;
  right: 20px;
  bottom: 80px;
  background: #16a085;
  color: #fff;
  padding: 10px 16px;
  border-radius: 30px;
  display: flex;
  align-items: center;
  gap: 6px;
  box-shadow: 0 4px 12px rgba(22, 160, 133, 0.3);
  z-index: 10;
  span { font-size: 14px; font-weight: 500; }
}

.score-box { padding: 20px; text-align: center; p { margin-bottom: 15px; font-size: 14px; color: #666; } }
.complete-form { padding: 10px 0; }
.detail-panel { padding: 18px 16px 24px; }
.detail-title { font-size: 16px; font-weight: 600; margin-bottom: 12px; }
.detail-row { display: flex; justify-content: space-between; padding: 6px 0; font-size: 13px; color: #555; gap: 12px; }
.detail-content { margin-top: 8px; padding: 10px; background: #f7f8fa; border-radius: 8px; color: #444; font-size: 13px; }
.detail-images { margin-top: 12px; display: flex; gap: 8px; flex-wrap: wrap; }
</style>
