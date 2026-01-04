<template>
  <div class="app-container">
    <el-card v-loading="loading">
      <template #header>
        <div class="flex-between">
          <span>房源详情</span>
          <el-button @click="goBack">返回</el-button>
        </div>
      </template>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="房源标题" :span="2">{{ detail.title }}</el-descriptions-item>
        <el-descriptions-item label="详细地址" :span="2">
          {{ detail.province }}{{ detail.city }}{{ detail.district }} {{ detail.address }}
        </el-descriptions-item>
        <el-descriptions-item label="月租金">
          <span class="price-text">¥{{ detail.rent }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="押金">¥{{ detail.deposit }}</el-descriptions-item>
        <el-descriptions-item label="面积">{{ detail.area }}㎡</el-descriptions-item>
        <el-descriptions-item label="户型">
          {{ detail.roomNum }}室{{ detail.hallNum }}厅{{ detail.toiletNum }}卫
        </el-descriptions-item>
        <el-descriptions-item label="楼层">{{ detail.floor }}/{{ detail.totalFloor }}层</el-descriptions-item>
        <el-descriptions-item label="朝向">{{ getDictLabel(dict.orientation, detail.orientation) }}</el-descriptions-item>
        <el-descriptions-item label="装修">{{ getDictLabel(dict.decoration, detail.decoration) }}</el-descriptions-item>
        <el-descriptions-item label="租赁类型">{{ detail.rentType === 1 ? '整租' : '合租' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="houseStatusMap[detail.status]?.type">
            {{ houseStatusMap[detail.status]?.text }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="付款方式">{{ getDictLabel(dict.payMethod, detail.payMethod) }}</el-descriptions-item>
        <el-descriptions-item label="配套设施" :span="2">
          <div v-if="parsedFacilities.length">
            <el-tag 
              v-for="item in parsedFacilities" 
              :key="item" 
              class="mr-10"
              size="small"
            >
              {{ getDictLabel(dict.facility, item) }}
            </el-tag>
          </div>
          <span v-else>暂无</span>
        </el-descriptions-item>
        <el-descriptions-item label="房源描述" :span="2">{{ detail.description || '暂无' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 房源图片 -->
      <div class="section-title">房源图片</div>
      <div class="image-list" v-if="detail.images?.length">
        <el-image
          v-for="(img, index) in detail.images"
          :key="index"
          :src="img"
          :preview-src-list="detail.images"
          fit="cover"
          class="house-image"
        />
      </div>
      <el-empty v-else description="暂无图片" :image-size="60" />

      <!-- 审核操作 -->
      <div class="action-buttons" v-if="detail.status === 0">
        <el-button type="success" @click="handleAudit(1)">审核通过</el-button>
        <el-button type="danger" @click="handleAudit(3)">审核拒绝</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getHouseDetail, auditHouse } from '@/api/house'
import { getDictByCode } from '@/api/dict'
import { houseStatusMap } from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const detail = ref({})
const dict = reactive({
  orientation: [],
  decoration: [],
  payMethod: [],
  facility: []
})

const parsedFacilities = computed(() => {
  if (!detail.value.facilities) return []
  try {
    return JSON.parse(detail.value.facilities)
  } catch (e) {
    // If it's not JSON, maybe it's a comma separated string or already an array
    if (Array.isArray(detail.value.facilities)) return detail.value.facilities
    return detail.value.facilities.split(',').filter(Boolean)
  }
})

async function fetchDetail() {
  loading.value = true
  try {
    const res = await getHouseDetail(route.params.id)
    detail.value = res.data || {}
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

async function fetchDicts() {
  try {
    const [orientationRes, decorationRes, payMethodRes, facilityRes] = await Promise.all([
      getDictByCode('orientation'),
      getDictByCode('decoration'),
      getDictByCode('pay_method'),
      getDictByCode('facility')
    ])
    dict.orientation = orientationRes.data || []
    dict.decoration = decorationRes.data || []
    dict.payMethod = payMethodRes.data || []
    dict.facility = facilityRes.data || []
  } catch (error) {
    console.error('获取字典失败', error)
  }
}

function getDictLabel(dictList, value) {
  if (!dictList || !value) return value
  const found = dictList.find(item => item.value === value)
  return found ? found.name : value
}

function goBack() {
  router.go(-1)
}

async function handleAudit(status) {
  if (status === 1) {
    await ElMessageBox.confirm('确定通过该房源吗？', '提示')
    await auditHouse(detail.value.id, { status: 1 })
    ElMessage.success('审核通过')
  } else {
    const { value } = await ElMessageBox.prompt('请输入拒绝原因', '审核拒绝', {
      inputType: 'textarea',
      inputPlaceholder: '请输入拒绝原因',
      inputValidator: (val) => {
        if (!val || !val.trim()) {
          return '请输入拒绝原因'
        }
        return true
      }
    })
    await auditHouse(detail.value.id, { status: 3, auditRemark: value })
    ElMessage.success('已拒绝')
  }
  fetchDetail()
}

onMounted(() => {
  fetchDetail()
  fetchDicts()
})
</script>

<style lang="scss" scoped>
.section-title {
  font-size: 16px;
  font-weight: bold;
  margin: 20px 0 15px;
  padding-left: 10px;
  border-left: 3px solid #409eff;
}

.image-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  
  .house-image {
    width: 200px;
    height: 150px;
    border-radius: 4px;
  }
}

.action-buttons {
  margin-top: 30px;
  text-align: center;
}

.mr-10 {
  margin-right: 10px;
}
</style>
