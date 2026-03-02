<template>
  <div class="publish-page">
    <van-nav-bar
      :title="isEdit ? '编辑房源' : '发布房源'"
      left-text="返回"
      left-arrow
      fixed
      placeholder
      @click-left="onClickLeft"
    />

    <van-form @submit="onSubmit" class="form-content">
      <!-- 1. 基础信息 -->
      <div class="section-title">基础信息</div>
      <van-cell-group inset>
        <van-field
          v-model="form.communityName"
          name="communityName"
          label="小区名称"
          placeholder="请输入小区名称"
          :rules="[{ required: true, message: '请填写小区名称' }]"
        />
        <van-field
          v-model="regionText"
          is-link
          readonly
          name="region"
          label="所在地区"
          placeholder="省/市/区"
          @click="showAreaPicker = true"
          :rules="[{ required: true, message: '请选择所在地区' }]"
        />
        <van-popup v-model:show="showAreaPicker" position="bottom">
          <van-area
            :area-list="areaList"
            @confirm="onConfirmArea"
            @cancel="showAreaPicker = false"
            :value="areaCode"
          />
        </van-popup>

        <van-field
          v-model="form.address"
          name="address"
          label="详细地址"
          placeholder="楼号/单元/门牌号"
          :rules="[{ required: true, message: '请填写详细地址' }]"
        />
      </van-cell-group>

      <!-- 2. 房源规格 -->
      <div class="section-title">房源规格</div>
      <van-cell-group inset>
        <van-field name="rentType" label="租赁方式">
          <template #input>
            <van-radio-group v-model="form.rentType" direction="horizontal">
              <van-radio :name="1">整租</van-radio>
              <van-radio :name="2">合租</van-radio>
            </van-radio-group>
          </template>
        </van-field>

        <van-field name="houseType" label="房屋类型">
          <template #input>
            <van-radio-group v-model="form.houseType" direction="horizontal">
              <van-radio :name="1">住宅</van-radio>
              <van-radio :name="2">公寓</van-radio>
              <van-radio :name="3">别墅</van-radio>
            </van-radio-group>
          </template>
        </van-field>

        <!-- 优化后的户型选择 -->
        <div class="room-config-card">
          <div class="card-header">
            <span class="label">户型</span>
            <span class="preview">{{ roomPreview }}</span>
          </div>
          
          <!-- 快捷标签 -->
          <div class="quick-tags">
            <span class="tag" @click="setRoomConfig(1, 1, 1)">1室1厅1卫</span>
            <span class="tag" @click="setRoomConfig(2, 1, 1)">2室1厅1卫</span>
            <span class="tag" @click="setRoomConfig(3, 1, 1)">3室1厅1卫</span>
            <span class="tag" @click="setRoomConfig(3, 2, 2)">3室2厅2卫</span>
          </div>

          <!-- 步进器控制 -->
          <div class="stepper-group">
            <div class="stepper-item">
              <span class="sub-label">室</span>
              <van-stepper v-model="form.roomNum" min="1" max="10" integer theme="round" button-size="22" disable-input />
            </div>
            <div class="stepper-item">
              <span class="sub-label">厅</span>
              <van-stepper v-model="form.hallNum" min="0" max="5" integer theme="round" button-size="22" disable-input />
            </div>
            <div class="stepper-item">
              <span class="sub-label">卫</span>
              <van-stepper v-model="form.toiletNum" min="1" max="5" integer theme="round" button-size="22" disable-input />
            </div>
          </div>
        </div>

        <van-field
          v-model="form.area"
          type="number"
          name="areaSize"
          label="面积(㎡)"
          placeholder="请输入建筑面积"
          :rules="[
            { required: true, message: '请填写面积' },
            { validator: val => Number(val) > 0, message: '需大于0' }
          ]"
        />

        <!-- 楼层组合输入 -->
        <van-field
          label="楼层"
          class="floor-group"
        >
          <template #input>
            <div class="floor-inputs">
              <input
                v-model="form.floor"
                type="number"
                inputmode="numeric"
                class="floor-input"
                placeholder="所在层"
                @blur="onFloorBlur"
              />
              <span class="separator">/</span>
              <input
                v-model="form.totalFloor"
                type="number"
                inputmode="numeric"
                class="floor-input"
                placeholder="总楼层"
                @blur="onFloorBlur"
              />
            </div>
          </template>
        </van-field>

        <van-field name="orientation" label="朝向">
          <template #input>
            <div class="tags-wrapper">
              <span v-if="loadingDict" style="font-size: 12px; color: #999;">加载中...</span>
              <span v-else-if="orientationOptions.length === 0" style="font-size: 12px; color: #999;">暂无数据</span>
              <span
                v-else
                v-for="item in orientationOptions"
                :key="item.value"
                :class="['tag-item', { active: form.orientation === item.value }]"
                @click="form.orientation = item.value"
              >
                {{ item.label }}
              </span>
            </div>
          </template>
        </van-field>

        <van-field
          v-model="decorationText"
          is-link
          readonly
          name="decoration"
          label="装修情况"
          placeholder="请选择装修"
          @click="onDecorationClick"
          :rules="[{ required: true, message: '请选择装修情况' }]"
        />
        <van-popup v-model:show="showDecorationPicker" position="bottom">
          <van-picker
            :columns="decorationOptions"
            @confirm="onConfirmDecoration"
            @cancel="showDecorationPicker = false"
            :loading="loadingDict"
          />
        </van-popup>

        <van-field
          v-model="form.buildYear"
          type="digit"
          name="buildYear"
          label="建造年份"
          placeholder="如：2010"
          :rules="[
            { validator: val => !val || (Number(val) >= 1900 && Number(val) <= new Date().getFullYear()), message: '年份不合理' }
          ]"
        />
      </van-cell-group>

      <!-- 3. 租金与租期 -->
      <div class="section-title">租金与租期</div>
      <van-cell-group inset>
        <van-field
          v-model="form.rent"
          type="digit"
          name="rent"
          label="租金(元/月)"
          placeholder="请输入月租金"
          :rules="[{ required: true, message: '请填写租金' }, { validator: val => Number(val) > 0, message: '需大于0' }]"
        />
        <van-field
          v-model="form.deposit"
          type="digit"
          name="deposit"
          label="押金(元)"
          placeholder="请输入押金金额"
        />
        <van-field
          v-model="payMethodText"
          is-link
          readonly
          name="payMethod"
          label="付款方式"
          placeholder="请选择付款方式"
          @click="onPayMethodClick"
          :rules="[{ required: true, message: '请选择付款方式' }]"
        />
        <van-popup v-model:show="showPayPicker" position="bottom">
          <van-picker
            :columns="payColumns"
            @confirm="onConfirmPay"
            @cancel="showPayPicker = false"
            :loading="loadingDict"
          />
        </van-popup>

        <van-field
          v-model="form.minLease"
          type="digit"
          name="minLease"
          label="最短租期(月)"
          placeholder="默认12个月"
          @blur="onMinLeaseBlur"
          :rules="[
             { validator: val => !val || Number(val) >= 1, message: '至少1个月' }
          ]"
        />
        
        <van-field
          v-model="form.checkInTime"
          is-link
          readonly
          name="checkInTime"
          label="入住时间"
          placeholder="请选择入住时间"
          @click="showCheckInPicker = true"
        />
        <van-popup v-model:show="showCheckInPicker" position="bottom">
          <van-date-picker
            @confirm="onConfirmCheckIn"
            @cancel="showCheckInPicker = false"
            :min-date="minDate"
          />
        </van-popup>
      </van-cell-group>

      <!-- 4. 详细描述 -->
      <div class="section-title">详细描述</div>
      <van-cell-group inset>
        <van-field
          v-model="form.title"
          name="title"
          label="标题"
          placeholder="吸引人的标题（如：整租·万科星园）"
          :rules="[{ required: true, message: '请填写标题' }]"
        />
        <van-field
          v-model="form.description"
          rows="3"
          autosize
          label="房源描述"
          type="textarea"
          placeholder="介绍一下房源的亮点、交通配套等..."
          show-word-limit
        />
        
        <!-- 配套设施 -->
        <div class="custom-field">
          <div class="label">配套设施</div>
          <div class="tags-wrapper">
             <span v-if="loadingDict" style="font-size: 12px; color: #999;">加载中...</span>
             <span v-else-if="facilityOptions.length === 0" style="font-size: 12px; color: #999;">暂无数据</span>
            <span
              v-else
              v-for="item in facilityOptions"
              :key="item.value"
              :class="['tag-item', { active: form.facilities.includes(item.value) }]"
              @click="toggleFacility(item.value)"
            >
              {{ item.label }}
            </span>
          </div>
        </div>

        <!-- 图片上传 -->
        <div class="custom-field">
          <div class="label">房源照片 (首张将作为封面)</div>
          <van-uploader
            v-model="fileList"
            :after-read="afterRead"
            :max-count="9"
            multiple
          />
        </div>
      </van-cell-group>

      <div class="submit-bar">
        <van-button round block type="primary" native-type="submit" :loading="submitting">
          {{ isEdit ? '保存修改' : '立即发布' }}
        </van-button>
      </div>
    </van-form>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { showToast, showLoadingToast, closeToast } from 'vant';
import { areaList } from '@vant/area-data'; 
import { uploadFile } from '@/api/file';
import { publishHouse, updateHouse, getLandlordHouseDetail } from '@/api/landlord';
import { getHouseDetail } from '@/api/house';
import { getDictList } from '@/api/dict';

const router = useRouter();
const route = useRoute();
const submitting = ref(false);
const loadingDict = ref(false);

const isEdit = computed(() => !!route.query.id);

// 表单数据
const form = reactive({
  title: '',
  province: '',
  city: '',
  cityAdcode: '',
  district: '',
  districtAdcode: '',
  communityName: '',
  address: '',
  rent: '',
  deposit: '',
  payMethod: '',
  rentType: 1,
  houseType: 1,
  area: '',
  roomNum: 1,
  hallNum: 0,
  toiletNum: 1,
  floor: '',
  totalFloor: '',
  orientation: '',
  decoration: '',
  buildYear: '',
  facilities: [],
  description: '',
  coverUrl: '',
  checkInTime: '',
  minLease: 12,
  imageUrls: []
});

// UI 状态
const regionText = ref('');
const decorationText = ref('');
const payMethodText = ref('');
const showAreaPicker = ref(false);
const showPayPicker = ref(false);
const showDecorationPicker = ref(false);
const showCheckInPicker = ref(false);
const fileList = ref([]);
const minDate = new Date();
const areaCode = ref(''); // 用于回显省市区

// 字典选项
const orientationOptions = ref([]);
const facilityOptions = ref([]);
const payColumns = ref([]);
const decorationOptions = ref([
    { text: '精装修', value: '精装修' },
    { text: '普通装修', value: '普通装修' },
    { text: '毛坯', value: '毛坯' }
]);

const roomPreview = computed(() => {
  return `${form.roomNum}室${form.hallNum}厅${form.toiletNum}卫`;
});

const setRoomConfig = (r, h, t) => {
  form.roomNum = r;
  form.hallNum = h;
  form.toiletNum = t;
};

const normalizeDict = (list) => {
  if (!list || !Array.isArray(list)) return [];
  return list.map(item => ({
    label: item.label ?? item.dictLabel ?? item.name ?? '',
    value: item.value ?? item.dictValue ?? item.code ?? ''
  }));
};

const loadDicts = async () => {
  loadingDict.value = true;
  try {
    const resOrientation = await getDictList('orientation');
    orientationOptions.value = normalizeDict(resOrientation.data);
    if (!isEdit.value && orientationOptions.value.length && !form.orientation) {
      form.orientation = orientationOptions.value[0].value;
    }
    
    const resFacility = await getDictList('facility');
    facilityOptions.value = normalizeDict(resFacility.data);
    
    const resPay = await getDictList('pay_method');
    const normalizedPay = normalizeDict(resPay.data);
    payColumns.value = normalizedPay.map(i => ({ text: i.label, value: i.value }));
    if(!isEdit.value && payColumns.value.length && !form.payMethod) {
      form.payMethod = payColumns.value[0].value;
      payMethodText.value = payColumns.value[0].text;
    }
    
    const resDecor = await getDictList('decoration');
    if(resDecor.data?.length) {
        const normalizedDecor = normalizeDict(resDecor.data);
        decorationOptions.value = normalizedDecor.map(i => ({ text: i.label, value: i.value }));
    }
  } catch (error) {
    console.error('字典加载失败', error);
  } finally {
    loadingDict.value = false;
  }
};

const loadDetail = async () => {
  if (!route.query.id) return;
  showLoadingToast({ message: '加载中...', forbidClick: true });
  try {
    const res = await getLandlordHouseDetail(route.query.id);
    const data = res.data;
    
    // 基础字段映射
    form.title = data.title;
    form.province = data.province;
    form.city = data.city;
    form.cityAdcode = data.cityAdcode || '';
    form.district = data.district;
    form.districtAdcode = data.districtAdcode || '';
    form.rent = data.monthlyRent; // 字段名差异
    form.deposit = data.deposit;
    form.rentType = data.rentType;
    form.houseType = data.houseType;
    form.area = data.area;
    form.roomNum = data.roomNum;
    form.hallNum = data.hallNum;
    form.toiletNum = data.toiletNum;
    form.floor = data.floor;
    form.totalFloor = data.totalFloor;
    form.orientation = data.orientation;
    form.buildYear = data.buildYear;
    form.description = data.description;
    form.checkInTime = data.checkInTime;
    form.minLease = data.minLease;

    // 字典文本回显
    form.payMethod = data.payMethod;
    payMethodText.value = data.payMethodLabel || data.payMethod;

    form.decoration = data.decoration;
    decorationText.value = data.decorationLabel || data.decoration;

    regionText.value = `${data.province || ''}/${data.city || ''}/${data.district || ''}`;
    // 省市区选择器回显（优先使用 districtAdcode）
    if (data.districtAdcode) {
      areaCode.value = data.districtAdcode;
    }

    // 图片回显 (字段名 images)
    if (data.images && data.images.length) {
      form.imageUrls = data.images; // 保持同步
      fileList.value = data.images.map((url, index) => ({
        url: url,
        status: 'done',
        message: '已上传',
        fileId: data.imageIds ? data.imageIds[index] : null
      }));
    } else if (data.coverUrl) {
       fileList.value = [{ url: data.coverUrl, status: 'done', message: '已上传' }];
    }

    // 配套设施回显 (后端返回的是 Label 数组，前端需要 Value 数组)
    if (data.facilities && Array.isArray(data.facilities)) {
      // 这里的 facilityOptions 已经在 loadDicts 中加载完毕
      // 尝试匹配 label，如果匹配不到则假设它就是 value (兼容处理)
      form.facilities = data.facilities.map(label => {
        const option = facilityOptions.value.find(opt => opt.label === label);
        return option ? option.value : label;
      });
    }

    // 地址拆分
    // 后端返回: "望京SOHO 北京市朝阳区阜通东大街6号院望京SOHO"
    // 策略: 取第一个空格前为小区名，后面为详细地址
    if (data.address) {
       const firstSpaceIdx = data.address.indexOf(' ');
       if (firstSpaceIdx > -1) {
           form.communityName = data.address.substring(0, firstSpaceIdx);
           form.address = data.address.substring(firstSpaceIdx + 1);
       } else {
           form.address = data.address;
           form.communityName = data.title.split(' ')[0] || ''; // 兜底尝试从标题获取
       }
    }

    closeToast();
  } catch (error) {
    console.error(error);
    showToast('获取详情失败');
    // router.back(); // 暂时注释，方便调试
  }
};

onMounted(async () => {
  await loadDicts();
  if (isEdit.value) {
    await loadDetail();
  }
});

// UI 交互
const onClickLeft = () => router.back();

const onDecorationClick = () => {
    if (loadingDict.value) return;
    if (decorationOptions.value.length === 0) return showToast('暂无装修选项');
    showDecorationPicker.value = true;
};

const onPayMethodClick = () => {
    if (loadingDict.value) return;
    if (payColumns.value.length === 0) return showToast('暂无付款方式');
    showPayPicker.value = true;
};

const onMinLeaseBlur = () => {
  if (!form.minLease) {
    form.minLease = 12;
  }
};

const onFloorBlur = () => {
  if (!form.floor && !form.totalFloor) return;

  const isPositiveInteger = (val) => {
    if (val === '' || val === null || val === undefined) return false;
    const num = Number(val);
    return Number.isInteger(num) && num > 0;
  };

  if (form.floor && !isPositiveInteger(form.floor)) {
    return showToast('所在层请输入正整数');
  }
  if (form.totalFloor && !isPositiveInteger(form.totalFloor)) {
    return showToast('总楼层请输入正整数');
  }
  if (form.floor && form.totalFloor && Number(form.floor) > Number(form.totalFloor)) {
    return showToast('所在层不能大于总楼层');
  }
};

const onConfirmArea = ({ selectedOptions }) => {
  showAreaPicker.value = false;
  regionText.value = selectedOptions.map((item) => item.text).join('/');
  form.province = selectedOptions[0]?.text;
  form.city = selectedOptions[1]?.text;
  form.district = selectedOptions[2]?.text;
  // vant area-data 的 value 就是 adcode
  form.cityAdcode = selectedOptions[1]?.value || '';
  form.districtAdcode = selectedOptions[2]?.value || '';
  // 保存 areaCode 用于回显
  areaCode.value = selectedOptions[2]?.value || '';
};

const onConfirmPay = ({ selectedOptions }) => {
  const opt = selectedOptions[0];
  form.payMethod = opt.value;
  payMethodText.value = opt.text;
  showPayPicker.value = false;
};

const onConfirmDecoration = ({ selectedOptions }) => {
  const opt = selectedOptions[0];
  form.decoration = opt.value;
  decorationText.value = opt.text;
  showDecorationPicker.value = false;
};

const onConfirmCheckIn = ({ selectedValues }) => {
  form.checkInTime = selectedValues.join('-');
  showCheckInPicker.value = false;
};

const toggleFacility = (val) => {
  const index = form.facilities.indexOf(val);
  if (index > -1) {
    form.facilities.splice(index, 1);
  } else {
    form.facilities.push(val);
  }
};

const afterRead = async (fileItem) => {
  const files = Array.isArray(fileItem) ? fileItem : [fileItem];
  for (const item of files) {
    item.status = 'uploading';
    item.message = '上传中...';
    try {
      const res = await uploadFile(item.file, 'HOUSE_IMAGE');
      if (res.code === 200 && res.data) {
         item.status = 'done';
         item.url = res.data.fullUrl;
         item.fileId = res.data.fileId; // Capture fileId from response 
      } else {
         item.status = 'failed';
         item.message = '上传失败';
         showToast('图片上传失败，请重试');
      }
    } catch (error) {
      item.status = 'failed';
      item.message = '网络错误';
      showToast('图片上传失败，请检查网络');
    }
  }
};

const onSubmit = async () => {
  const isPositiveInteger = (val) => {
    if (val === '' || val === null || val === undefined) return false;
    const num = Number(val);
    return Number.isInteger(num) && num > 0;
  };

  if (!isPositiveInteger(form.floor) || !isPositiveInteger(form.totalFloor)) {
    return showToast('楼层请输入正整数');
  }
  if (Number(form.floor) > Number(form.totalFloor)) {
    return showToast('所在层不能大于总楼层');
  }
  if (!form.minLease) {
    form.minLease = 12;
  }

  const validImages = fileList.value
    .filter(item => item.status === 'done' && item.url);

  const validImageUrls = validImages.map(item => item.url);
  const validImageIds = validImages.map(item => item.fileId).filter(id => id); // Filter out undefined/null
    
  if (validImageUrls.length === 0) return showToast('请至少上传一张房源图片');

  // 构造提交数据
  const submitData = {
      title: form.title,
      province: form.province,
      city: form.city,
      cityAdcode: form.cityAdcode,
      district: form.district,
      districtAdcode: form.districtAdcode,
      address: `${form.communityName} ${form.address}`.trim(),
      rent: Number(form.rent),
      deposit: Number(form.deposit),
      payMethod: form.payMethod,
      rentType: Number(form.rentType),
      houseType: Number(form.houseType),
      area: Number(form.area),
      roomNum: Number(form.roomNum),
      hallNum: Number(form.hallNum),
      toiletNum: Number(form.toiletNum),
      floor: Number(form.floor),
      totalFloor: Number(form.totalFloor),
      orientation: form.orientation,
      decoration: form.decoration,
      buildYear: Number(form.buildYear),
      facilities: form.facilities,
      description: form.description,
      coverUrl: validImageUrls[0],
      imageUrls: validImageUrls,
      imageIds: validImageIds,
      checkInTime: form.checkInTime, // 已经是 yyyy-MM-dd 格式
      minLease: Number(form.minLease)
  };
  
  submitting.value = true;
  showLoadingToast({ message: isEdit.value ? '保存中...' : '发布中...', forbidClick: true });
  
  try {
    const res = isEdit.value 
      ? await updateHouse(route.query.id, submitData)
      : await publishHouse(submitData);
    
    if (res.code === 200) {
      closeToast();
      showToast({ type: 'success', message: isEdit.value ? '保存成功' : '发布成功' });
      setTimeout(() => router.back(), 1500);
    } else {
      showToast(res.message || (isEdit.value ? '保存失败' : '发布失败'));
    }
  } catch (error) {
    showToast('网络异常');
  } finally {
    submitting.value = false;
  }
};
</script>

<style lang="scss" scoped>
.publish-page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 80px;

  .section-title {
    padding: 16px 16px 8px;
    font-size: 14px;
    color: #969799;
    font-weight: 500;
  }

  // 优化后的户型卡片
  .room-config-card {
    background: #fff;
    margin: 0 16px;
    padding: 16px;
    border-radius: 8px; /* 模拟 inset 效果 */
    
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 12px;
      
      .label {
        font-size: 14px;
        color: #323233;
      }
      .preview {
        font-size: 14px;
        color: #16a085;
        font-weight: 600;
      }
    }

    .quick-tags {
      display: flex;
      gap: 8px;
      flex-wrap: wrap;
      margin-bottom: 16px;
      
      .tag {
        padding: 4px 10px;
        background: #f5f5f5;
        border-radius: 4px;
        font-size: 12px;
        color: #666;
        transition: all 0.2s;
        
        &:active {
          background: #e0e0e0;
        }
      }
    }

    .stepper-group {
      display: flex;
      flex-direction: column;
      gap: 12px;

      .stepper-item {
        display: flex;
        justify-content: space-between;
        align-items: center;
        
        .sub-label {
          font-size: 14px;
          color: #666;
        }
      }
    }
  }

  // 楼层组合输入
  .floor-group {
    :deep(.van-field__control) {
      width: 100%;
    }

    .floor-inputs {
      display: flex;
      align-items: center;
      gap: 8px;
    }

    .floor-input {
      flex: 0 0 56px;
      text-align: center;
      background: #f7f8fa;
      border-radius: 4px;
      padding: 6px;
      border: none;
      font-size: 14px;
    }

    .separator {
      color: #999;
      font-size: 16px;
      line-height: 1;
    }
  }

  .tags-wrapper {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;

    .tag-item {
      padding: 4px 12px;
      background: #f5f5f5;
      border-radius: 4px;
      font-size: 12px;
      color: #666;
      border: 1px solid transparent;
      transition: all 0.2s;

      &.active {
        background: #e8f5f2;
        color: #16a085;
        border-color: #16a085;
        font-weight: 500;
      }
    }
  }
  
  .custom-field {
    padding: 10px 16px;
    .label {
      font-size: 14px;
      color: #323233;
      margin-bottom: 10px;
    }
  }

  .submit-bar {
    position: fixed;
    bottom: 0; left: 0; right: 0;
    padding: 10px 16px;
    background: #fff;
    box-shadow: 0 -2px 10px rgba(0,0,0,0.05);
    z-index: 100;
  }
}
</style>
