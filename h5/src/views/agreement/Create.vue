<template>
  <div class="agreement-create-page">
    <van-nav-bar
      title="申请签约"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <div class="content">
      <!-- 房源预览 -->
      <section class="card house-preview" v-if="house">
        <van-image :src="house.images?.[0]" width="100" height="75" radius="8" fit="cover" />
        <div class="house-info">
          <h3 class="title Van-ellipsis">{{ house.title }}</h3>
          <p class="price">{{ house.monthlyRent }}元/月</p>
          <p class="address">{{ house.address }}</p>
        </div>
      </section>

      <!-- 合同信息 -->
      <section class="card">
        <h3 class="section-title">租期及租金</h3>
        <van-cell-group :border="false">
          <van-cell title="开始日期" :value="form.startDate || '点击选择'" is-link @click="showStartCalendar = true" />
          <van-cell title="租期(月)" :value="leaseMonthsDisplay" is-link @click="showLeasePicker = true" />
          <van-cell title="结束日期" :value="form.endDate || '-'" />
          <van-field
            label="月租金"
            v-model="form.rentMoney"
            type="number"
            placeholder="请输入月租金"
            input-align="right"
            readonly
          />
          <van-field
            label="押金金额"
            v-model="form.depositMoney"
            type="number"
            placeholder="请输入押金金额"
            input-align="right"
            readonly
          />
          <van-cell title="付款方式" :value="payMethodLabel || '-'" />
          <van-cell title="付款日" :value="payDayDisplay" is-link @click="showPayDayPicker = true" />
        </van-cell-group>
        <div class="bill-summary" v-if="firstPayTotal">
          首期应付：<span>¥{{ firstPayTotal }}</span>
          （押金 ¥{{ depositTotal }} + 首期租金 ¥{{ firstRentTotal }}）
        </div>
      </section>

      <!-- 租客信息 -->
      <section class="card">
        <h3 class="section-title">承租人信息</h3>
        <van-cell-group :border="false">
          <van-field label="姓名" v-model="form.tenantName" placeholder="请填写姓名" input-align="right" />
          <van-field label="手机号" v-model="form.tenantPhone" type="tel" placeholder="请填写手机号" input-align="right" />
        </van-cell-group>
      </section>

      <div class="tips">
        <van-icon name="info-o" />
        提交申请后需等待房东确认，确认后方可进行在线签署。
      </div>
    </div>

    <!-- 底部操作栏 -->
    <div class="bottom-bar">
      <van-button type="primary" block round :loading="submitting" @click="onSubmit">
        提交申请
      </van-button>
    </div>

    <!-- 各种弹窗 -->
    <van-calendar
      v-model:show="showStartCalendar"
      :min-date="minStartDate"
      @confirm="onConfirmStart"
      color="#16a085"
    />
    <van-popup v-model:show="showLeasePicker" position="bottom" round>
      <van-picker
        :columns="leaseMonthColumns"
        @confirm="onConfirmLease"
        @cancel="showLeasePicker = false"
      />
    </van-popup>
    <van-popup v-model:show="showPayDayPicker" position="bottom" round>
      <van-picker
        :columns="payDayColumns"
        @confirm="onConfirmPayDay"
        @cancel="showPayDayPicker = false"
      />
    </van-popup>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast } from 'vant'
import dayjs from 'dayjs'
import { getHouseDetail } from '@/api/house'
import { getDictList } from '@/api/dict'
import { createAgreement } from '@/api/agreement'

const router = useRouter()
const route = useRoute()

const house = ref(null)
const submitting = ref(false)
const showStartCalendar = ref(false)
const showLeasePicker = ref(false)
const showPayDayPicker = ref(false)

const payDayColumns = [
  { text: '5', value: 5 },
  { text: '10', value: 10 },
  { text: '15', value: 15 },
  { text: '20', value: 20 },
  { text: '25', value: 25 }
]

const form = reactive({
  houseId: route.params.houseId,
  landlordId: null,
  startDate: '',
  endDate: '',
  rentMoney: '',
  depositMoney: '',
  payMethod: '',
  payDay: 5,
  leaseMonths: 0,
  tenantName: '',
  tenantPhone: ''
})

const minStartDate = ref(new Date())
const leaseMonthColumns = ref([])
const payMethodMap = ref({})

const leaseMonthsDisplay = computed(() => {
  return form.leaseMonths ? `${form.leaseMonths} 个月` : '点击选择'
})

const payDayDisplay = computed(() => {
  return form.payDay ? `每月${form.payDay}日` : '点击选择'
})

const firstRentTotal = computed(() => {
  if (!form.rentMoney || !form.payMethod) return ''
  const payMonths = parsePayMonths(form.payMethod)
  return (Number(form.rentMoney) * payMonths).toFixed(2)
})

const depositTotal = computed(() => {
  if (!form.rentMoney || !form.payMethod) return ''
  const depositMonths = parseDepositMonths(form.payMethod)
  return (Number(form.rentMoney) * depositMonths).toFixed(2)
})

const firstPayTotal = computed(() => {
  if (!firstRentTotal.value || !depositTotal.value) return ''
  return (Number(firstRentTotal.value) + Number(depositTotal.value)).toFixed(2)
})

onMounted(async () => {
  const houseId = route.params.houseId
  if (houseId) {
    try {
      const [res, resPay] = await Promise.all([
        getHouseDetail(houseId),
        getDictList('pay_method')
      ])
      house.value = res.data || res // 兼容不同返回结构
      form.rentMoney = house.value.monthlyRent || house.value.rent
      form.payMethod = house.value.payMethod || ''
      form.landlordId = house.value.landlordId
      form.leaseMonths = house.value.minLease || 1
      leaseMonthColumns.value = buildLeaseOptions(form.leaseMonths, 36)

      const payList = resPay?.data || []
      const map = {}
      payList.forEach((item) => {
        const label = item.label ?? item.dictLabel ?? item.name ?? ''
        const value = item.value ?? item.dictValue ?? item.code ?? ''
        if (value) {
          map[value] = label || value
        }
      })
      payMethodMap.value = map

      const today = dayjs().startOf('day')
      const checkInDate = house.value.checkInTime ? dayjs(house.value.checkInTime) : null
      const minDate = checkInDate && checkInDate.isAfter(today) ? checkInDate : today
      minStartDate.value = minDate.toDate()
      form.startDate = minDate.format('YYYY-MM-DD')
      updateEndDate()
      updateDepositMoney()
    } catch (e) {
      showToast('获取房源信息失败')
    }
  }
})

const onConfirmStart = (date) => {
  form.startDate = dayjs(date).format('YYYY-MM-DD')
  updateEndDate()
  showStartCalendar.value = false
}

const onConfirmLease = ({ selectedOptions }) => {
  form.leaseMonths = selectedOptions[0].value
  updateEndDate()
  showLeasePicker.value = false
}

const onConfirmPayDay = ({ selectedOptions }) => {
  form.payDay = selectedOptions[0].value
  showPayDayPicker.value = false
}

const updateEndDate = () => {
  if (!form.startDate || !form.leaseMonths) return
  form.endDate = dayjs(form.startDate).add(form.leaseMonths, 'month').subtract(1, 'day').format('YYYY-MM-DD')
}

const updateDepositMoney = () => {
  if (!form.rentMoney || !form.payMethod) return
  const depositMonths = parseDepositMonths(form.payMethod)
  form.depositMoney = (Number(form.rentMoney) * depositMonths).toFixed(2)
}

const buildLeaseOptions = (minLease, maxLease) => {
  const options = []
  const start = Math.max(1, minLease || 1)
  const end = Math.max(start, maxLease)
  for (let i = start; i <= end; i++) {
    options.push({ text: `${i} 个月`, value: i })
  }
  return options
}

const parsePayMonths = (payMethod) => {
  const match = (payMethod || '').match(/^y(\d+)f(\d+)$/i)
  if (!match) return 1
  return Number(match[2]) || 1
}

const parseDepositMonths = (payMethod) => {
  const match = (payMethod || '').match(/^y(\d+)f(\d+)$/i)
  if (!match) return 1
  return Number(match[1]) || 1
}

const payMethodLabel = computed(() => {
  const mapped = payMethodMap.value[form.payMethod]
  if (mapped) return mapped
  const match = (form.payMethod || '').match(/^y(\d+)f(\d+)$/i)
  if (!match) return form.payMethod
  return `押${match[1]}付${match[2]}`
})

const onSubmit = async () => {
  if (!form.startDate || !form.endDate) return showToast('请选择租期')
  if (!form.payMethod) return showToast('房源未配置付款方式')
  if (!form.tenantName) return showToast('请填写姓名')
  if (!form.tenantPhone) return showToast('请填写手机号')

  submitting.value = true
  try {
    await createAgreement(form)
    showToast('提交申请成功')
    router.replace('/user/agreements')
  } catch (e) {
    console.error(e)
  } finally {
    submitting.value = false
  }
}
</script>

<style lang="scss" scoped>
.agreement-create-page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 80px;
}

.content {
  padding: 12px;
}

.card {
  background: #fff;
  border-radius: 12px;
  padding: 16px;
  margin-bottom: 12px;
}

.house-preview {
  display: flex;
  gap: 12px;
  .house-info {
    flex: 1;
    .title {
      font-size: 15px;
      font-weight: bold;
      margin-bottom: 4px;
    }
    .price {
      color: #ff4d4f;
      font-weight: bold;
      font-size: 16px;
    }
    .address {
      font-size: 12px;
      color: #999;
      margin-top: 4px;
    }
  }
}

.section-title {
  font-size: 14px;
  font-weight: bold;
  margin-bottom: 12px;
  color: #333;
}

.tips {
  font-size: 12px;
  color: #999;
  text-align: center;
  margin-top: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
}

.bill-summary {
  margin-top: 12px;
  font-size: 12px;
  color: #666;
  background: #f6ffed;
  border: 1px solid #b7eb8f;
  padding: 8px 10px;
  border-radius: 8px;
  span {
    color: #fa541c;
    font-weight: bold;
    margin: 0 4px;
  }
}

.bottom-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 12px 20px;
  padding-bottom: calc(12px + env(safe-area-inset-bottom));
  background: #fff;
}
</style>
