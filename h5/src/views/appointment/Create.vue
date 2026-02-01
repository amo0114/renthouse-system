<template>
  <div class="appointment-create-page">
    <van-nav-bar
      title="预约看房"
      left-arrow
      @click-left="onClickLeft"
    />

    <div class="form-container">
      <van-form @submit="onSubmit">
        <van-cell-group inset>
          <van-field
            v-model="formData.appointDate"
            is-link
            readonly
            name="appointDate"
            label="预约日期"
            placeholder="点击选择日期"
            @click="showCalendar = true"
            :rules="[{ required: true, message: '请选择预约日期' }]"
          />
          <van-calendar v-model:show="showCalendar" @confirm="onConfirmDate" :min-date="minDate" />

          <van-field
            v-model="timeDisplayText"
            is-link
            readonly
            name="timeDisplayText"
            label="时间段"
            placeholder="点击选择时间段"
            @click="showTimePicker = true"
            :rules="[{ required: true, message: '请选择时间段' }]"
          />
          <van-popup v-model:show="showTimePicker" position="bottom">
            <van-picker
              :columns="timeOptions"
              @confirm="onConfirmTime"
              @cancel="showTimePicker = false"
            />
          </van-popup>

          <van-field
            v-model="formData.contactName"
            name="contactName"
            label="联系人"
            placeholder="请输入联系人姓名"
            :rules="[{ required: true, message: '请输入联系人姓名' }]"
          />

          <van-field
            v-model="formData.contactPhone"
            type="tel"
            name="contactPhone"
            label="手机号"
            placeholder="请输入联系人手机号"
            :rules="[
              { required: true, message: '请输入手机号' },
              { pattern: /^1[3-9]\d{9}$/, message: '手机号格式错误' }
            ]"
          />

          <van-field
            v-model="formData.message"
            rows="3"
            autosize
            label="备注"
            type="textarea"
            maxlength="200"
            placeholder="请输入备注信息（选填）"
            show-word-limit
          />
        </van-cell-group>

        <div style="margin: 16px;">
          <van-button round block type="primary" native-type="submit" :loading="loading">
            提交预约
          </van-button>
        </div>
      </van-form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { showToast, showSuccessToast } from 'vant';
import { createAppointment } from '@/api/appointment';

const router = useRouter();
const route = useRoute();
const houseId = route.params.houseId;

const showCalendar = ref(false);
const showTimePicker = ref(false);
const loading = ref(false);

const minDate = new Date();

// 定义时间段配置
const slots = [
  { text: '上午 (09:00-12:00)', code: 'AM_09_12', start: '09:00', end: '12:00', label: '上午' },
  { text: '下午 (14:00-18:00)', code: 'PM_14_18', start: '14:00', end: '18:00', label: '下午' },
  { text: '晚上 (19:00-21:00)', code: 'EV_19_21', start: '19:00', end: '21:00', label: '晚上' },
  { text: '全天 (09:00-21:00)', code: 'ALL_09_21', start: '09:00', end: '21:00', label: '全天' }, // 保留全天选项，视需求而定
];

// 构造 Picker 选项
const timeOptions = slots.map(slot => ({ text: slot.text, value: slot.code, ...slot }));

// 显示在输入框的文本
const timeDisplayText = ref('');

const formData = ref({
  houseId: Number(houseId), // Ensure numeric
  appointDate: '',
  appointStart: '',
  appointEnd: '',
  timeSlotCode: '',
  timeSlotText: '',
  contactName: '',
  contactPhone: '',
  message: ''
});

const onConfirmDate = (date) => {
  formData.value.appointDate = `${date.getFullYear()}-${(date.getMonth() + 1).toString().padStart(2, '0')}-${date.getDate().toString().padStart(2, '0')}`;
  showCalendar.value = false;
};

const onConfirmTime = ({ selectedOptions }) => {
  const slot = selectedOptions[0];
  timeDisplayText.value = slot.text;
  
  // 填充 hidden fields
  formData.value.appointStart = slot.start;
  formData.value.appointEnd = slot.end;
  formData.value.timeSlotCode = slot.code;
  formData.value.timeSlotText = slot.label; // "下午" vs "下午 (14:00-18:00)" - User asked for "下午", so using label
  
  showTimePicker.value = false;
};

const onClickLeft = () => {
  router.back();
};

const onSubmit = async () => {
  if (!houseId) {
    showToast('参数错误：房源ID丢失');
    return;
  }

  if (formData.value.appointDate && formData.value.appointStart) {
    const startTime = new Date(`${formData.value.appointDate}T${formData.value.appointStart}:00`);
    if (Number.isNaN(startTime.getTime())) {
      showToast('预约时间格式错误');
      return;
    }
    if (startTime.getTime() - Date.now() < 24 * 60 * 60 * 1000) {
      showToast('预约时间需至少提前24小时');
      return;
    }
  }
  
  loading.value = true;
  try {
    const res = await createAppointment(formData.value);
    showSuccessToast('预约提交成功');
    // 跳转到我的预约列表
    router.replace('/user/appointments');
  } catch (error) {
    console.error(error);
    if (error.response?.data?.msg) {
        showToast(error.response.data.msg);
    } else {
        showToast('提交失败，请重试');
    }
  } finally {
    loading.value = false;
  }
};
</script>

<style lang="scss" scoped>
.appointment-create-page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 20px;
}

.form-container {
  margin-top: 12px;
}
</style>
