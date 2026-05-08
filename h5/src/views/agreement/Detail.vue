<template>
  <div class="agreement-detail-page">
    <van-nav-bar
      title="合同详情"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <div class="content" v-if="detail">
      <!-- 状态头 -->
      <div class="status-header" :class="'status-' + detail.status">
        <van-icon name="info-o" size="24" />
        <div class="status-info">
          <h3>{{ getStatusName(detail.status) }}</h3>
          <p>{{ getStatusTip(detail.status) }}</p>
        </div>
      </div>

      <!-- 基本信息 -->
      <section class="card">
        <div class="section-title">租赁信息</div>
        <van-cell title="合同编号" :value="detail.contractNo" />
        <van-cell title="租期" :value="detail.startDate + ' 至 ' + detail.endDate" />
        <van-cell title="租金" :value="detail.rentMoney + '元/月'" />
        <van-cell title="押金" :value="detail.depositMoney + '元'" />
        <van-cell title="付款方式" :value="detail.payMethod" />
        <van-cell title="付款日" :value="'每月 ' + detail.payDay + ' 日'" />
      </section>

      <!-- 合同内容 -->
      <section class="card content-card">
        <div class="section-title">合同条款</div>
        <div class="html-content" v-html="detail.content || '合同条款加载中...'"></div>
      </section>

      <!-- 签名区域 -->
      <section class="card sign-card">
        <div class="section-title">签署信息</div>
        <div class="sign-row">
          <div class="sign-box">
            <p class="label">租客签名</p>
            <div class="sign-img-wrapper" v-if="detail.tenantSign">
              <van-image :src="detail.tenantSign" fit="contain" />
              <p class="time">{{ detail.tenantSignTime }}</p>
            </div>
            <div class="sign-placeholder" v-else>未签署</div>
          </div>
          <div class="sign-box">
            <p class="label">房东签名</p>
            <div class="sign-img-wrapper" v-if="detail.landlordSign">
              <van-image :src="detail.landlordSign" fit="contain" />
              <p class="time">{{ detail.landlordSignTime }}</p>
            </div>
            <div class="sign-placeholder" v-else>未签署</div>
          </div>
        </div>
      </section>
    </div>

    <!-- 底部操作栏 -->
    <div class="bottom-bar" v-if="detail && showBottomBar">
      <!-- 租客操作 -->
      <template v-if="isTenant">
        <van-button v-if="canTenantSign" type="primary" block round @click="showSignPad = true">
          立即签署
        </van-button>
        <van-button v-if="canTenantCancel" block round @click="onCancel">
          取消申请
        </van-button>
      </template>

      <!-- 房东操作 -->
      <template v-if="isLandlord">
        <van-button v-if="canLandlordApprove" type="primary" block round @click="onApprove">
          同意申请
        </van-button>
        <van-button v-if="canLandlordSign" type="primary" block round @click="showSignPad = true">
          确认签署(生效)
        </van-button>
        <van-button v-if="canLandlordReject" type="danger" plain block round @click="onReject">
          拒绝/作废
        </van-button>
      </template>
    </div>

    <van-popup v-model:show="showSignPad" position="bottom" round>
      <div class="sign-popup">
        <div class="sign-header">
          <span>手写签名</span>
          <van-icon name="cross" @click="showSignPad = false" />
        </div>
        <van-signature
          ref="signatureRef"
          :line-width="3"
          pen-color="#111"
          background-color="#fff"
          @submit="onSignatureSubmit"
          @clear="onSignatureClear"
        />
        <div class="sign-tips">点击确认提交签名</div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { getAgreementDetail, tenantSign, landlordSign, approveAgreement, rejectAgreement, cancelAgreement } from '@/api/agreement'
import { uploadFile } from '@/api/file'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const detail = ref(null)
const showSignPad = ref(false)
const signatureRef = ref(null)
const signing = ref(false)

const currentUserId = computed(() => userStore.userInfo && userStore.userInfo.id)
const isLandlord = computed(() => detail.value && currentUserId.value && detail.value.landlordId == currentUserId.value)
const isTenant = computed(() => detail.value && currentUserId.value && detail.value.tenantId == currentUserId.value)

const fetchData = async () => {
  try {
    const res = await getAgreementDetail(route.params.id)
    detail.value = res.data || null
  } catch (e) {
    showToast('获取详情失败')
  }
}

onMounted(fetchData)

const statusNameToCode = {
  '待签署': 0,
  '待房东签': 1,
  '待租客签': 2,
  '已生效': 3,
  '已到期': 4,
  '已解约': 5,
  '已作废': 6
}

const normalizeStatusCode = (status) => {
  if (status === null || status === undefined) return null
  if (typeof status === 'number') return status
  if (typeof status === 'string') {
    return statusNameToCode[status] ?? null
  }
  return null
}

const getStatusName = (status) => {
  if (typeof status === 'string') return status
  const map = { 0: '待签署', 1: '待房东签', 2: '待租客签', 3: '已生效', 4: '已到期', 5: '已解约', 6: '已作废' }
  return map[status] || '未知'
}

const getStatusTip = (status) => {
  const code = normalizeStatusCode(status)
  const map = {
    0: '等待房东审核',
    1: '等待房东确认签署',
    2: '房东已同意，请尽快签署',
    3: '合同已生效，受法律保护',
    4: '合同期限已届满',
    5: '合同已提前解除',
    6: '合同已作废'
  }
  return map[code] || ''
}

// 按钮显示逻辑
const canTenantSign = computed(() => {
  // 租客且状态为 待签署(0-虽然此时应由房东先审) 或 待租客签(2)
  // 根据业务流：申请(0) -> 房东审 -> 待租客签(2) -> 租客签 -> 待房东签(1)
  // 所以租客只能在 2 时签署。(如果业务允许0直接签也行，但按Agent A设计是先审后签)
  return isTenant.value && detail.value && normalizeStatusCode(detail.value.status) === 2
})

const canTenantCancel = computed(() => {
  const code = normalizeStatusCode(detail.value?.status)
  return isTenant.value && code !== null && code < 3 // 生效前可取消
})

const canLandlordApprove = computed(() => {
  return isLandlord.value && detail.value && normalizeStatusCode(detail.value.status) === 0 // 待签署/待审批
})

const canLandlordSign = computed(() => {
  return isLandlord.value && detail.value && normalizeStatusCode(detail.value.status) === 1 // 待房东签
})

const canLandlordReject = computed(() => {
  const code = normalizeStatusCode(detail.value?.status)
  return isLandlord.value && code !== null && code < 3 // 生效前可拒绝
})

const showBottomBar = computed(() => 
  canTenantSign.value || canTenantCancel.value || 
  canLandlordApprove.value || canLandlordSign.value || canLandlordReject.value
)

// 操作处理
const onSignatureSubmit = async (data) => {
  if (!data?.image || signing.value) return
  signing.value = true
  try {
    const file = dataUrlToFile(data.image, 'agreement-sign.png')
    const res = await uploadFile(file, 'AGREEMENT_SIGN', {
      objectId: detail.value.id,
      objectType: 'agreement'
    })
    const signUrl = res.data?.fullUrl || res.data?.url
    if (!signUrl) {
      showToast('签名上传失败')
      return
    }
    if (isLandlord.value) {
      await landlordSign(detail.value.id, signUrl)
    } else {
      await tenantSign(detail.value.id, signUrl)
    }
    showToast('签署成功')
    showSignPad.value = false
    signatureRef.value?.clear?.()
    fetchData()
  } catch (e) {
    console.error(e)
  } finally {
    signing.value = false
  }
}

const onSignatureClear = () => {
  showToast('已清空')
}

const dataUrlToFile = (dataUrl, filename) => {
  const arr = dataUrl.split(',')
  const mimeMatch = arr[0].match(/:(.*?);/)
  const mime = mimeMatch ? mimeMatch[1] : 'image/png'
  const bstr = atob(arr[1])
  let n = bstr.length
  const u8arr = new Uint8Array(n)
  while (n--) {
    u8arr[n] = bstr.charCodeAt(n)
  }
  return new File([u8arr], filename, { type: mime })
}

const onApprove = async () => {
  try {
    await approveAgreement(detail.value.id)
    showToast('已同意')
    fetchData()
  } catch (e) { console.error(e) }
}

const onReject = () => {
  showConfirmDialog({
    title: '拒绝/作废',
    message: '确认要拒绝该合同申请吗？',
  }).then(async () => {
    try {
      await rejectAgreement(detail.value.id)
      showToast('已拒绝')
      fetchData()
    } catch (e) { console.error(e) }
  })
}

// ... (onCancel 保持不变)
const onCancel = () => {
  showConfirmDialog({
    title: '取消申请',
    message: '确认要取消此次签约申请吗？取消后无法恢复。',
  }).then(async () => {
    try {
      await cancelAgreement(detail.value.id)
      showToast('已取消')
      fetchData()
    } catch (e) { console.error(e) }
  }).catch(() => {})
}
</script>

<style lang="scss" scoped>
.agreement-detail-page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 80px;
}

.status-header {
  padding: 24px 20px;
  background: #fff;
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 12px;
  &.status-3 { background: #e8f5e9; .status-info h3 { color: #2e7d32; } }
  &.status-0, &.status-1, &.status-2 { background: #fff8e1; .status-info h3 { color: #f57f17; } }
  
  .status-info {
    h3 { font-size: 18px; font-weight: bold; margin-bottom: 4px; }
    p { font-size: 13px; color: #666; }
  }
}

.card {
  background: #fff;
  margin: 12px;
  padding: 16px;
  border-radius: 12px;
  .section-title { font-size: 14px; font-weight: bold; margin-bottom: 12px; color: #333; }
}

.content-card {
  .html-content {
    font-size: 13px;
    color: #666;
    line-height: 1.8;
    background: #fafafa;
    padding: 12px;
    border-radius: 8px;
  }
}

.sign-row {
  display: flex;
  gap: 12px;
  .sign-box {
    flex: 1;
    background: #f9f9f9;
    padding: 12px;
    border-radius: 8px;
    text-align: center;
    .label { font-size: 12px; color: #999; margin-bottom: 8px; }
    .sign-img-wrapper {
      height: 60px;
      .time { font-size: 10px; color: #ccc; margin-top: 4px; }
    }
    .sign-placeholder { font-size: 13px; color: #ccc; height: 60px; line-height: 60px; }
  }
}

.sign-confirm-text {
  padding: 20px;
  text-align: center;
  font-size: 14px;
  color: #666;
}

.sign-popup {
  padding: 16px;
}

.sign-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 14px;
  font-weight: bold;
  padding-bottom: 8px;
}

.sign-tips {
  text-align: center;
  font-size: 12px;
  color: #999;
  margin-top: 8px;
}

.bottom-bar {
  position: fixed;
  bottom: 0; left: 0; right: 0;
  padding: 12px 20px;
  padding-bottom: calc(12px + env(safe-area-inset-bottom));
  background: #fff;
  display: flex;
  gap: 12px;
}
</style>
