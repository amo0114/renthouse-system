<template>
  <div class="guide-detail-page">
    <van-nav-bar title="租房须知" left-arrow fixed placeholder @click-left="router.back()" />

    <div class="state-wrap" v-if="loading">
      <van-loading vertical color="#16a085">加载中...</van-loading>
    </div>

    <div class="state-wrap" v-else-if="notFound">
      <van-empty description="未找到该须知">
        <van-button round type="primary" size="small" @click="goHome">返回首页</van-button>
      </van-empty>
    </div>

    <main class="content" v-else>
      <h1 class="title">{{ guide.title }}</h1>
      <p class="sub-title">为保障你的租住安全，建议完整阅读以下内容。</p>

      <div class="article">{{ articleContent }}</div>

      <div class="tips">
        <van-icon name="warning-o" size="14" />
        <span>如遇到疑似诈骗房源，请立即停止转账并联系平台客服。</span>
      </div>
    </main>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getDictList } from '@/api/dict'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const notFound = ref(false)
const guide = ref({
  title: '',
  value: '',
  style: ''
})

const GUIDE_CONTENT_MAP = {
  contract_tips: `1. 核验主体信息：确认出租方身份与房屋产权/授权文件一致。
2. 看清租金与支付规则：月租、押金、支付周期、逾期违约责任要写清楚。
3. 明确费用边界：水电燃气、物业费、网费、停车费由谁承担必须列明。
4. 约定房屋与设施状态：交接时建议拍照留证，清点家电家具并形成清单。
5. 违约与退租条款：提前解约、转租限制、押金退还条件要有明确时间点。`,
  rent_reference: `1. 同一区域价格波动较大，建议结合地铁距离、楼龄、装修与朝向综合判断。
2. 不要只看挂牌价，务必确认是否包含物业费、采暖费及其他附加费用。
3. 对比至少 3-5 套同类房源，再决定是否签约，避免冲动下单。
4. 对“明显低于市场价”的房源保持警惕，优先核验房源真实性后再支付。`,
  fake_house_tips: `1. 警惕“先交定金再看房”：正规流程应先验房再签约付款。
2. 核对房源图片与实景是否一致，重点关注户型、朝向、楼层和周边环境。
3. 拒绝私下交易：尽量通过平台留痕沟通与支付，降低纠纷风险。
4. 要求查看关键证件：产权证明、身份证明、委托书（如中介代办）。
5. 发现异常及时举报：保留聊天记录、转账凭证和合同截图。`
}

const articleContent = computed(() => {
  const styleText = typeof guide.value.style === 'string' ? guide.value.style.trim() : ''
  if (styleText) return styleText
  return GUIDE_CONTENT_MAP[guide.value.value] || '当前条目暂未配置详细内容，请稍后再试。'
})

const goHome = () => {
  router.replace('/home')
}

const loadDetail = async () => {
  const id = decodeURIComponent(String(route.params.id || '')).trim()
  if (!id) {
    notFound.value = true
    return
  }

  loading.value = true
  notFound.value = false
  try {
    const res = await getDictList('rent_guide')
    const list = Array.isArray(res.data) ? res.data : []
    const current = list.find((item) => String(item.value) === id)

    if (!current) {
      notFound.value = true
      return
    }

    guide.value = {
      title: current.label || current.name || '租房须知',
      value: String(current.value || ''),
      style: current.style || ''
    }
  } catch (error) {
    console.error('获取租房须知详情失败', error)
    showToast('加载失败，请稍后重试')
    notFound.value = true
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, loadDetail, { immediate: true })
</script>

<style lang="scss" scoped>
.guide-detail-page {
  min-height: 100vh;
  background: #f7f8fa;
}

.state-wrap {
  min-height: calc(100vh - 46px);
  display: flex;
  align-items: center;
  justify-content: center;
}

.content {
  margin: 12px;
  padding: 16px;
  background: #fff;
  border-radius: 12px;
  border: 1px solid #eef2f7;
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.06);
}

.title {
  margin: 0;
  font-size: 20px;
  line-height: 1.4;
  color: #1f2937;
}

.sub-title {
  margin: 10px 0 14px;
  color: #6b7280;
  font-size: 13px;
  line-height: 1.5;
}

.article {
  color: #374151;
  font-size: 15px;
  line-height: 1.9;
  white-space: pre-line;
}

.tips {
  margin-top: 18px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #fef8f2;
  border: 1px solid #faebd7;
  color: #8a5a21;
  font-size: 13px;
  display: flex;
  align-items: flex-start;
  gap: 6px;
}
</style>
