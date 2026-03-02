<template>
  <div class="bill-page">
    <van-nav-bar title="我的账单" left-arrow fixed placeholder @click-left="$router.back()" />

    <van-tabs v-model:active="activeTab" sticky @change="onTabChange" color="#16a085">
      <van-tab title="全部" :name="-1" />
      <van-tab title="待支付" :name="0" />
      <van-tab title="已支付" :name="1" />
      <van-tab title="已逾期" :name="2" />
      <van-tab title="已作废" :name="3" />
    </van-tabs>

    <div v-if="houseTitle" class="filter-tip">仅显示：{{ houseTitle }} 的账单</div>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <template v-if="list.length > 0">
          <div class="bill-card" v-for="item in list" :key="item.id">
            <div class="card-header">
              <span class="bill-no">账单号：{{ item.billNo || '-' }}</span>
              <van-tag :type="getStatusType(item.status)">
                {{ getStatusText(item.status) }}
              </van-tag>
            </div>

            <div class="card-body">
              <div class="title-row">
                <span class="house-title">{{ item.houseTitle || '未知房源' }}</span>
                <span class="bill-month">{{ item.billMonth || '-' }}</span>
              </div>
              <div class="meta-row">
                <span>应付日期：{{ formatDate(item.dueDate) }}</span>
                <span>类型：{{ getBillTypeText(item.billType) }}</span>
              </div>
              <div class="amount-row">
                <span class="label">应付总额</span>
                <span class="amount">￥{{ formatAmount(item.totalAmount) }}</span>
              </div>
            </div>

            <div class="card-footer">
              <van-button size="small" plain @click="openDetail(item)">详情</van-button>
              <van-button
                v-if="isWaitPay(item.status)"
                size="small"
                type="primary"
                @click="openPay(item)"
              >
                去支付
              </van-button>
            </div>
          </div>
        </template>

        <van-empty v-else-if="finished" description="暂无账单">
          <van-button round type="primary" class="bottom-button" @click="$router.push('/house')">
            去看房源
          </van-button>
        </van-empty>
      </van-list>
    </van-pull-refresh>

    <van-popup v-model:show="detailVisible" position="bottom" round>
      <div class="detail-panel" v-if="currentBill">
        <div class="panel-header">
          <span>账单详情</span>
          <van-icon name="cross" @click="detailVisible = false" />
        </div>

        <div class="panel-section">
          <div class="row"><span>账单编号</span><span>{{ currentBill.billNo || '-' }}</span></div>
          <div class="row"><span>房源标题</span><span>{{ currentBill.houseTitle || '未知房源' }}</span></div>
          <div class="row"><span>账单月份</span><span>{{ currentBill.billMonth || '-' }}</span></div>
          <div class="row"><span>应付日期</span><span>{{ formatDate(currentBill.dueDate) }}</span></div>
          <div class="row"><span>状态</span><span>{{ getStatusText(currentBill.status) }}</span></div>
        </div>

        <div class="panel-section">
          <div class="section-title">费用拆分</div>
          <div class="row" v-for="item in buildFeeList(currentBill)" :key="item.key">
            <span>{{ item.label }}</span>
            <span>￥{{ formatAmount(item.amount) }}</span>
          </div>
          <div class="row total">
            <span>应付总额</span>
            <span>￥{{ formatAmount(currentBill.totalAmount) }}</span>
          </div>
          <div class="row remark" v-if="currentBill.otherRemark">
            <span>其他说明</span>
            <span>{{ currentBill.otherRemark }}</span>
          </div>
        </div>
      </div>
    </van-popup>

    <van-action-sheet
      v-model:show="payVisible"
      :actions="payActions"
      cancel-text="取消"
      @select="handlePaySelect"
    />
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { getMyBillPage, payBill } from '@/api/bill'

const route = useRoute()
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const pageNo = ref(1)
const pageSize = 10
const activeTab = ref(-1)

const detailVisible = ref(false)
const payVisible = ref(false)
const currentBill = ref(null)

const payActions = [
  { name: '支付宝', value: 1 },
  { name: '微信', value: 2 },
  { name: '银行卡', value: 3 },
  { name: '现金', value: 4 }
]

// 状态映射：定义账单各状态对应的文本和展示类型（颜色）
const statusMap = {
  0: { text: '待支付', type: 'danger' },
  1: { text: '已支付', type: 'success' },
  2: { text: '已逾期', type: 'warning' },
  3: { text: '已作废', type: 'default' }
}

// 账单类型映射
const billTypeMap = {
  1: '月租',
  2: '押金',
  3: '水电费',
  4: '其他'
}

/**
 * 状态码标准化处理
 * 后端可能返回数字也可能返回对应的枚举字符串，这里统一处理为数字编码
 */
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

// 是否为“待支付”状态，用于决定是否显示“支付”按钮
const isWaitPay = (status) => normalizeStatusCode(status) === 0

const getBillTypeText = (type) => billTypeMap[type] || '其他'

const formatAmount = (amount) => {
  if (amount === null || amount === undefined || amount === '') return '0.00'
  const num = Number(amount)
  if (Number.isNaN(num)) return String(amount)
  return num.toFixed(2)
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return String(dateStr).slice(0, 10)
}

const buildFeeList = (bill) => {
  const items = [
    { key: 'rent', label: '租金', amount: bill.rentAmount },
    { key: 'water', label: '水费', amount: bill.waterFee },
    { key: 'electric', label: '电费', amount: bill.electricFee },
    { key: 'gas', label: '燃气费', amount: bill.gasFee },
    { key: 'property', label: '物业费', amount: bill.propertyFee },
    { key: 'other', label: '其他费用', amount: bill.otherFee }
  ]
  return items.filter(item => Number(item.amount) > 0)
}

// 列表加载逻辑（支持分页和下拉刷新）
const agreementId = computed(() => route.query.agreementId ? String(route.query.agreementId) : null)
const houseTitle = computed(() => route.query.houseTitle ? String(route.query.houseTitle) : '')

const onLoad = async () => {
  try {
    const params = {
      pageNo: pageNo.value,
      pageSize,
      status: activeTab.value === -1 ? undefined : activeTab.value,
      agreementId: agreementId.value || undefined
    }
    const res = await getMyBillPage(params)
    const page = res.data || {}
    const records = page.records || []

    // 如果是刷新操作，先清空原列表
    if (refreshing.value) {
      list.value = []
      refreshing.value = false
    }

    list.value.push(...records)
    loading.value = false

    // 判断是否还有更多数据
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

const openDetail = (bill) => {
  currentBill.value = bill
  detailVisible.value = true
}

const openPay = (bill) => {
  currentBill.value = bill
  payVisible.value = true
}

// 支付选择处理
const handlePaySelect = async (action) => {
  const bill = currentBill.value
  if (!bill) return
  payVisible.value = false
  try {
    // 弹出确认框确认支付金额和方式
    await showConfirmDialog({
      title: '确认支付',
      message: `支付方式：${action.name}\n支付金额：￥${formatAmount(bill.totalAmount)}`
    })
    
    // 调用支付 API
    await payBill(bill.id, {
      payType: action.value, // 支付方式编号
      payAmount: bill.totalAmount // 支付金额
    })
    
    showToast('支付成功')
    onTabChange() // 支付成功后重新加载当前标签页数据
  } catch (error) {
    if (error !== 'cancel') {
      showToast('支付失败')
    }
  }
}
</script>

<style lang="scss" scoped>
.bill-page {
  min-height: 100vh;
  background: #f7f8fa;
}

.bill-card {
  margin: 12px 12px 0;
  background: #fff;
  border-radius: 12px;
  padding: 12px 14px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}

.filter-tip {
  margin: 8px 12px 0;
  padding: 8px 10px;
  background: #fff;
  color: #666;
  font-size: 12px;
  border-radius: 10px;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.04);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;

  .bill-no {
    font-size: 12px;
    color: #999;
  }
}

.card-body {
  display: flex;
  flex-direction: column;
  gap: 6px;

  .title-row {
    display: flex;
    align-items: center;
    justify-content: space-between;

    .house-title {
      font-size: 15px;
      color: #333;
      font-weight: 600;
      flex: 1;
      margin-right: 8px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .bill-month {
      font-size: 12px;
      color: #999;
    }
  }

  .meta-row {
    display: flex;
    justify-content: space-between;
    font-size: 12px;
    color: #666;
  }

  .amount-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-top: 4px;

    .label {
      font-size: 12px;
      color: #999;
    }

    .amount {
      font-size: 18px;
      font-weight: 600;
      color: #16a085;
    }
  }
}

.card-footer {
  margin-top: 10px;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.detail-panel {
  padding: 16px 16px 24px;

  .panel-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    font-size: 16px;
    font-weight: 600;
    margin-bottom: 12px;
  }

  .panel-section {
    background: #f7f8fa;
    border-radius: 10px;
    padding: 12px;
    margin-bottom: 12px;

    .section-title {
      font-size: 13px;
      color: #666;
      margin-bottom: 8px;
    }

    .row {
      display: flex;
      justify-content: space-between;
      font-size: 13px;
      color: #333;
      padding: 4px 0;
    }

    .total {
      font-weight: 600;
    }

    .remark {
      color: #666;
      font-size: 12px;
    }
  }
}

.bottom-button {
  margin-top: 12px;
  width: 160px;
}
</style>
