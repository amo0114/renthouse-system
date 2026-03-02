<template>
  <div class="receipt-page">
    <van-nav-bar title="收款明细" left-arrow fixed placeholder @click-left="$router.back()" />

    <van-tabs v-model:active="activeTab" sticky @change="onTabChange" color="#16a085">
      <van-tab title="全部" :name="-1" />
      <van-tab title="已支付" :name="1" />
      <van-tab title="待支付" :name="0" />
      <van-tab title="已退款" :name="2" />
    </van-tabs>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <template v-if="list.length > 0">
          <div class="receipt-card" v-for="item in list" :key="item.id">
            <div class="card-header">
              <div class="payer">
                <van-image
                  round
                  width="36"
                  height="36"
                  :src="item.payerAvatar || defaultAvatar"
                />
                <div class="payer-info">
                  <div class="payer-name">{{ item.payerName || '租客' }}</div>
                  <div class="bill-no">账单号：{{ item.billNo || '-' }}</div>
                </div>
              </div>
              <van-tag :type="getStatusType(item.status)">
                {{ getStatusText(item.status) }}
              </van-tag>
            </div>

            <div class="card-body">
              <div class="house-title">{{ item.houseTitle || '未知房源' }}</div>
              <div class="meta-row">
                <span>支付方式：{{ getPayTypeText(item.payType) }}</span>
                <span>支付时间：{{ formatDateTime(item.payTime) }}</span>
              </div>
            </div>

            <div class="card-footer">
              <span class="amount">￥{{ formatAmount(item.payAmount) }}</span>
            </div>
          </div>
        </template>

        <van-empty v-else-if="finished" description="暂无收款记录">
          <van-button round type="primary" class="bottom-button" @click="$router.push('/house')">
            去看房源
          </van-button>
        </van-empty>
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { getLandlordPaymentPage } from '@/api/bill'

const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const pageNo = ref(1)
const pageSize = 10
const activeTab = ref(-1)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

const statusMap = {
  0: { text: '待支付', type: 'warning' },
  1: { text: '已支付', type: 'success' },
  2: { text: '已退款', type: 'default' }
}

const payTypeMap = {
  1: '支付宝',
  2: '微信',
  3: '银行卡',
  4: '现金'
}

const normalizeStatusCode = (status) => {
  if (typeof status === 'number') return status
  if (typeof status === 'string') {
    const entry = Object.entries(statusMap).find(([, v]) => v.text === status)
    if (entry) return Number(entry[0])
  }
  return null
}

const getStatusText = (status) => {
  const code = normalizeStatusCode(status)
  return statusMap[code]?.text || (typeof status === 'string' ? status : '未知')
}

const getStatusType = (status) => {
  const code = normalizeStatusCode(status)
  return statusMap[code]?.type || 'default'
}

const getPayTypeText = (type) => payTypeMap[type] || '-'

const formatAmount = (amount) => {
  if (amount === null || amount === undefined || amount === '') return '0.00'
  const num = Number(amount)
  if (Number.isNaN(num)) return String(amount)
  return num.toFixed(2)
}

const formatDateTime = (val) => {
  if (!val) return '-'
  return String(val).replace('T', ' ').slice(0, 16)
}

const onLoad = async () => {
  try {
    const params = {
      pageNo: pageNo.value,
      pageSize,
      status: activeTab.value === -1 ? undefined : activeTab.value
    }
    const res = await getLandlordPaymentPage(params)
    const page = res.data || {}
    const records = page.records || []

    if (refreshing.value) {
      list.value = []
      refreshing.value = false
    }

    list.value.push(...records)
    loading.value = false

    if (records.length < pageSize) {
      finished.value = true
    } else {
      pageNo.value += 1
    }
  } catch (error) {
    loading.value = false
    finished.value = true
  }
}

const onRefresh = () => {
  finished.value = false
  loading.value = true
  pageNo.value = 1
  onLoad()
}

const onTabChange = () => {
  list.value = []
  pageNo.value = 1
  loading.value = true
  finished.value = false
  onLoad()
}
</script>

<style lang="scss" scoped>
.receipt-page {
  min-height: 100vh;
  background: #f7f8fa;
}

.receipt-card {
  margin: 12px 12px 0;
  background: #fff;
  border-radius: 12px;
  padding: 12px 14px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;

  .payer {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .payer-info {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }

  .payer-name {
    font-size: 14px;
    font-weight: 600;
    color: #333;
  }

  .bill-no {
    font-size: 12px;
    color: #999;
  }
}

.card-body {
  margin-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 6px;

  .house-title {
    font-size: 14px;
    color: #333;
    font-weight: 500;
  }

  .meta-row {
    display: flex;
    justify-content: space-between;
    font-size: 12px;
    color: #666;
  }
}

.card-footer {
  margin-top: 10px;
  display: flex;
  justify-content: flex-end;

  .amount {
    font-size: 18px;
    font-weight: 600;
    color: #16a085;
  }
}

.bottom-button {
  margin-top: 12px;
  width: 160px;
}
</style>
