<template>
  <div class="agreement-list-page">
    <van-nav-bar
      :title="isLandlord ? '房东合同管理' : '我的合同'"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <van-tabs v-model:active="activeTab" sticky offset-top="46" @change="onTabChange">
      <van-tab title="全部" name="" />
      <van-tab title="签署中" name="0,1,2" />
      <van-tab title="已生效" name="3" />
      <van-tab title="已结束" name="4,5,6" />
    </van-tabs>

    <van-tabs
      v-if="isLandlord"
      v-model:active="roleView"
      type="card"
      class="role-tabs"
      sticky
      offset-top="90"
      @change="onRoleChange"
    >
      <van-tab title="我是房东" name="landlord" />
      <van-tab title="我是租客" name="tenant" />
    </van-tabs>

    <div class="notice-bar">
      <van-icon name="info-o" />
      合同状态变更会同步到消息通知
      <span class="notice-link" @click="goMessage">去查看</span>
    </div>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="onLoad"
      >
        <div class="agreement-item" v-for="item in list" :key="item.id" @click="toDetail(item.id)">
          <div class="item-header">
            <span class="no">合同编号：{{ item.contractNo }}</span>
            <van-tag :type="getStatusType(item.status)">{{ getStatusName(item.status) }}</van-tag>
          </div>
          <div class="item-body">
            <h3 class="title">{{ item.houseTitle || '房源信息' }}</h3>
            <p class="info">租期：{{ item.startDate }} 至 {{ item.endDate }}</p>
            <p class="price">月租金：<span>{{ item.rentMoney }}</span> 元</p>
          </div>
          <div class="item-footer">
            <van-button 
              v-if="item.status === 0 || item.status === 2" 
              size="small" 
              plain 
              round 
              type="primary"
            >
              去签署
            </van-button>
            <van-button v-else size="small" plain round>查看详情</van-button>
          </div>
        </div>
        <van-empty
          v-if="finished && list.length === 0"
          :description="roleView === 'landlord' ? '暂无房东相关合同' : '暂无租客相关合同'"
        />
      </van-list>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getMyAgreementPage, getLandlordAgreementPage } from '@/api/agreement'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()
const list = ref([])
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const activeTab = ref('')
const page = ref(1)
const isLandlord = ref(false) // 是否为房东视角
const roleView = ref('landlord')

onMounted(() => {
  // 判断角色: 2=房东
  isLandlord.value = userStore.userInfo && userStore.userInfo.role === 2
  roleView.value = isLandlord.value ? 'landlord' : 'tenant'
})

const onTabChange = () => {
  resetList()
  onLoad()
}

const onRoleChange = () => {
  resetList()
  onLoad()
}

const onLoad = async () => {
  try {
    const params = {
      pageNo: page.value, // 后端通常是 pageNo
      pageSize: 10,
      statusList: activeTab.value === '' ? null : activeTab.value.split(',').map(Number)
    }
    
    // 根据角色选择接口
    const apiFunc = isLandlord.value && roleView.value === 'landlord'
      ? getLandlordAgreementPage
      : getMyAgreementPage
    const res = await apiFunc(params)
    const pageData = res.data || {}
    
    if (refreshing.value) {
      refreshing.value = false
    }

    list.value.push(...(pageData.records || []))
    loading.value = false
    
    if (list.value.length >= Number(pageData.total || 0)) {
      finished.value = true
    } else {
      page.value++
    }
  } catch (e) {
    loading.value = false
    finished.value = true
  }
}

const onRefresh = () => {
  refreshing.value = true
  resetList()
  onLoad()
}

const resetList = () => {
  list.value = []
  finished.value = false
  loading.value = true
  page.value = 1
}

const goMessage = () => {
  router.push('/user/message')
}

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
  const map = {
    0: '待签署',
    1: '待房东签',
    2: '待租客签',
    3: '已生效',
    4: '已到期',
    5: '已解约',
    6: '已作废'
  }
  return map[status] || '未知'
}

const getStatusType = (status) => {
  const code = normalizeStatusCode(status)
  if (code === 3) return 'success'
  if (code === 0 || code === 1 || code === 2) return 'warning'
  if (code === 5 || code === 6) return 'danger'
  return 'default'
}

const toDetail = (id) => {
  router.push(`/agreement/detail/${id}`)
}
</script>

<style lang="scss" scoped>
.agreement-list-page {
  min-height: 100vh;
  background: #f7f8fa;
}

.agreement-item {
  background: #fff;
  margin: 12px;
  padding: 16px;
  border-radius: 12px;
  .item-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding-bottom: 12px;
    border-bottom: 1px solid #f5f5f5;
    .no {
      font-size: 12px;
      color: #999;
    }
  }
  .item-body {
    padding: 12px 0;
    .title {
      font-size: 15px;
      font-weight: bold;
      margin-bottom: 8px;
    }
    .info {
      font-size: 13px;
      color: #666;
      margin-bottom: 4px;
    }
    .price {
      font-size: 13px;
      color: #666;
      span {
        color: #ff4d4f;
        font-weight: bold;
        font-size: 16px;
      }
    }
  }
  .item-footer {
    display: flex;
    justify-content: flex-end;
    padding-top: 12px;
    border-top: 1px solid #f5f5f5;
  }
}

.notice-bar {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  margin: 8px 12px 0;
  font-size: 12px;
  color: #666;
  background: #fffbe6;
  border: 1px solid #ffe58f;
  border-radius: 8px;
}

.notice-link {
  color: #1677ff;
  margin-left: 4px;
}

.role-tabs {
  margin: 8px 12px 0;
  .van-tabs__wrap {
    border-radius: 999px;
    background: #fff;
    padding: 4px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.06);
  }
  .van-tab {
    border-radius: 999px;
    font-size: 13px;
    padding: 4px 12px;
  }
  .van-tab--active {
    background: linear-gradient(135deg, #1a73e8, #42a5f5);
    color: #fff;
  }
}
</style>
