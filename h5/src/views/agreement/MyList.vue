<template>
  <div class="agreement-list-page">
    <van-nav-bar
      :title="isLandlord ? '房东合同管理' : '我的合同'"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    >
      <template #right v-if="isLandlord">
        <div class="role-switch" @click="showRoleSheet = true">
          <span class="role-tag" :class="roleView">
            {{ roleView === 'landlord' ? '房东' : '租客' }}
          </span>
          <van-icon name="arrow-down" size="12" />
        </div>
      </template>
    </van-nav-bar>

    <!-- 角色切换弹窗 -->
    <van-action-sheet
      v-model:show="showRoleSheet"
      :actions="roleActions"
      cancel-text="取消"
      close-on-click-action
      @select="onRoleSelect"
    />

    <van-tabs v-model:active="activeTab" sticky offset-top="46" @change="onTabChange">
      <van-tab title="全部" name="" />
      <van-tab title="签署中" name="0,1,2" />
      <van-tab title="已生效" name="3" />
      <van-tab title="已结束" name="4,5,6" />
    </van-tabs>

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
              @click.stop="toDetail(item.id)"
            >
              去签署
            </van-button>
            <van-button v-else size="small" plain round @click.stop="toDetail(item.id)">查看详情</van-button>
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
import { ref, computed, onMounted } from 'vue'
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
const isLandlord = computed(() => userStore.isLandlord)
// 使用 store 中的 roleView，保持状态
const roleView = computed(() => userStore.roleView)
const showRoleSheet = ref(false)

const roleActions = [
  { name: '我是房东', value: 'landlord', subname: '查看作为房东的合同' },
  { name: '我是租客', value: 'tenant', subname: '查看作为租客的合同' }
]

onMounted(() => {
  userStore.ensureRoleView()
})

const onRoleSelect = (action) => {
  if (action.value !== roleView.value) {
    userStore.setRoleView(action.value)
    onRoleChange()
  }
}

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
    // 强制校正视角，保持与消息页严格一致
    userStore.ensureRoleView()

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
// 使用全局变量
$primary: $primary-color;

.agreement-list-page {
  min-height: 100vh;
  background: #f7f8fa;
}

// 角色切换按钮
.role-switch {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border-radius: 12px;
  background: #f5f5f5;
  cursor: pointer;

  .role-tag {
    font-size: 12px;
    font-weight: 500;
    padding: 2px 6px;
    border-radius: 8px;
    background: #e8e8e8;
    color: #666;

    &.landlord {
      background: rgba(22, 160, 133, 0.15);
      color: #16a085;
    }

    &.tenant {
      background: rgba(255, 153, 0, 0.15);
      color: #ff9900;
    }
  }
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
</style>
