<template>
  <div class="repair-apply-page">
    <van-nav-bar
      title="发起报修"
      left-arrow
      fixed
      placeholder
      @click-left="router.back()"
    />

    <div class="form-container">
      <van-form @submit="onSubmit">
        <van-cell-group inset>
          <van-field
            v-model="formData.title"
            label="报修标题"
            placeholder="请简要描述问题（如：水龙头漏水）"
            required
            :rules="[{ required: true, message: '请填写标题' }]"
          />

          <van-field
            label="租住房源"
            required
            :is-link="!lockAgreement"
            readonly
            :model-value="selectedAgreementLabel"
            @click="!lockAgreement && (showAgreementPicker = true)"
          />
          
          <van-field
            label="报修类型"
            required
            is-link
            readonly
            :model-value="getTypeName(formData.type)"
            @click="showTypePicker = true"
          />

          <van-field
            v-model="formData.content"
            label="详细描述"
            type="textarea"
            rows="3"
            autosize
            maxlength="200"
            show-word-limit
            placeholder="请详细说明故障情况，方便师傅准备工具"
            required
            :rules="[{ required: true, message: '请填写详细描述' }]"
          />

          <van-field label="故障图片">
            <template #input>
              <van-uploader v-model="fileList" :after-read="afterRead" multiple :max-count="3" />
            </template>
          </van-field>

          <van-field
            v-model="formData.contactPhone"
            label="联系电话"
            type="tel"
            placeholder="请输入联系电话"
            required
            :rules="[{ required: true, message: '请填写联系电话' }]"
          />

          <van-field
            v-model="formData.availableTime"
            label="上门时间"
            placeholder="如：工作日18点后，周六全天"
            required
            :rules="[{ required: true, message: '请填写方便上门的时间' }]"
          />
        </van-cell-group>

        <div class="submit-btn">
          <van-button block type="primary" native-type="submit" :loading="submitting">
            提交报修
          </van-button>
        </div>
      </van-form>
    </div>

    <!-- 合同选择器 -->
    <van-popup v-model:show="showAgreementPicker" position="bottom" round>
      <van-picker
        :columns="agreementColumns"
        @confirm="onAgreementConfirm"
        @cancel="showAgreementPicker = false"
      />
    </van-popup>

    <!-- 类型选择器 -->
    <van-popup v-model:show="showTypePicker" position="bottom" round>
      <van-picker
        :columns="typeColumns"
        @confirm="onTypeConfirm"
        @cancel="showTypePicker = false"
      />
    </van-popup>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { submitRepair } from '@/api/repair'
import { uploadFile } from '@/api/file'
import { getMyAgreementPage } from '@/api/agreement'
import { getDictList } from '@/api/dict'

const route = useRoute()
const router = useRouter()
const submitting = ref(false)
const showTypePicker = ref(false)
const showAgreementPicker = ref(false)
const lockAgreement = computed(() => Boolean(route.query.agreementId))

const formData = reactive({
  agreementId: null,
  title: '',
  type: 1,
  content: '',
  images: '',
  imageFileIds: [],
  contactPhone: '',
  availableTime: ''
})

const fileList = ref([])
const agreementColumns = ref([])
const typeColumns = ref([])

const getTypeName = (val) => {
  const normalized = Number(val)
  return typeColumns.value.find(item => Number(item.value) === normalized)?.text || ''
}

const selectedAgreementLabel = computed(() => {
  const found = agreementColumns.value.find(item => item.value === formData.agreementId)
  if (found) return found.text
  const presetTitle = route.query.houseTitle ? String(route.query.houseTitle) : ''
  const presetEndDate = route.query.endDate ? String(route.query.endDate) : ''
  if (presetTitle) {
    return `${presetTitle}（至${presetEndDate || '-'}）`
  }
  return '请选择租住房源'
})

const onAgreementConfirm = ({ selectedOptions }) => {
  formData.agreementId = selectedOptions[0].value
  showAgreementPicker.value = false
}

const onTypeConfirm = ({ selectedOptions }) => {
  formData.type = Number(selectedOptions[0].value)
  showTypePicker.value = false
}

const uploadSingleFile = async (item) => {
  item.status = 'uploading'
  item.message = '上传中...'
  try {
    const res = await uploadFile(item.file, 'REPAIR_IMAGE')
    const data = res?.data || {}
    item.status = 'done'
    item.url = data.fullUrl || data.url || ''
    item.fileId = data.fileId || ''
  } catch (error) {
    item.status = 'failed'
    item.message = '上传失败'
  }
}

const afterRead = async (file) => {
  if (Array.isArray(file)) {
    await Promise.all(file.map(uploadSingleFile))
    return
  }
  await uploadSingleFile(file)
}

const onSubmit = async () => {
  submitting.value = true
  try {
    if (!formData.agreementId) {
      showToast('请选择租住房源')
      return
    }
    // 提取上传成功的图片URL
    const imageUrls = fileList.value
      .filter(item => item.status === 'done')
      .map(item => item.url)
      .filter(Boolean)
    const imageFileIds = fileList.value
      .filter(item => item.status === 'done' && item.fileId)
      .map(item => item.fileId)
      .filter(Boolean)
    formData.images = imageUrls.join(',')
    formData.imageFileIds = imageFileIds

    await submitRepair(formData)
    showToast('提交成功')
    router.back()
  } catch (error) {
    console.error(error)
  } finally {
    submitting.value = false
  }
}

const loadAgreements = async () => {
  try {
    const res = await getMyAgreementPage({
      pageNo: 1,
      pageSize: 50,
      statusList: [3]
    })
    const records = res.data?.records || []
    agreementColumns.value = records.map(item => ({
      text: `${item.houseTitle || '未知房源'}（至${item.endDate || '-'}）`,
      value: item.id
    }))
    const presetId = route.query.agreementId ? String(route.query.agreementId) : null
    if (presetId) {
      formData.agreementId = presetId
    } else if (agreementColumns.value.length > 0) {
      formData.agreementId = agreementColumns.value[0].value
    }
  } catch (error) {
    agreementColumns.value = []
  }
}

const loadRepairTypes = async () => {
  const fallback = [
    { text: '水电问题', value: 1 },
    { text: '家电故障', value: 2 },
    { text: '家具损坏', value: 3 },
    { text: '门窗问题', value: 4 },
    { text: '其他', value: 5 }
  ]
  try {
    const res = await getDictList('repair_type')
    const records = res.data || []
    const options = records
      .map(item => ({
        text: item.label ?? '',
        value: Number(item.value)
      }))
      .filter(item => item.text && !Number.isNaN(item.value))
    typeColumns.value = options.length > 0 ? options : fallback
  } catch (error) {
    typeColumns.value = fallback
  }

  const exists = typeColumns.value.some(item => Number(item.value) === Number(formData.type))
  if (!exists && typeColumns.value.length > 0) {
    formData.type = Number(typeColumns.value[0].value)
  }
}

onMounted(() => {
  loadRepairTypes()
  loadAgreements()
})
</script>

<style lang="scss" scoped>
.repair-apply-page {
  min-height: 100vh;
  background: #f7f8fa;
}
.form-container {
  padding-top: 12px;
}
.submit-btn {
  margin: 30px 16px;
}
</style>
