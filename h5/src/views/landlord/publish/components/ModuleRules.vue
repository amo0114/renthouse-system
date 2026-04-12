<template>
  <div class="publish-module">
    <van-nav-bar
      title="填写租约要求"
      left-text="取消"
      right-text="保存"
      fixed
      placeholder
      @click-left="$emit('cancel')"
      @click-right="$emit('confirm')"
    />

    <div class="module-content">
      <van-cell-group inset class="form-group">
        <template #title>
          <div class="group-header">
            <span>租金与租期</span>
          </div>
        </template>
        <van-field
          v-model="form.deposit"
          type="digit"
          label="押金金额"
          placeholder="请输入金额"
          required
          label-class="field-label"
        >
          <template #right-icon><span class="unit">元</span></template>
        </van-field>

        <van-field
          v-model="payMethodText"
          is-link
          readonly
          label="付款方式"
          placeholder="请选择"
          @click="showPayPicker = true"
          required
          label-class="field-label"
        />

        <van-field
          v-model="form.checkInTime"
          is-link
          readonly
          label="入住日期"
          placeholder="请选择"
          @click="showCheckInPicker = true"
          required
          label-class="field-label"
        />

        <van-field
          v-model="form.minLease"
          type="digit"
          label="最短租期"
          placeholder="例如：12"
          required
          label-class="field-label"
        >
          <template #right-icon><span class="unit">个月</span></template>
        </van-field>
      </van-cell-group>
      
      <div class="business-tip">
        <p>注：整租通常采用“押一付三”，合租通常采用“押一付一”。</p>
      </div>
    </div>

    <!-- Popups -->
    <van-popup v-model:show="showPayPicker" position="bottom" round>
      <van-picker
        :columns="dictOptions.payMethod"
        @confirm="onConfirmPay"
        @cancel="showPayPicker = false"
      />
    </van-popup>

    <van-popup v-model:show="showCheckInPicker" position="bottom" round>
      <van-date-picker
        @confirm="onConfirmCheckIn"
        @cancel="showCheckInPicker = false"
        :min-date="new Date()"
      />
    </van-popup>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue';

const props = defineProps({
  form: { type: Object, required: true },
  dictOptions: { type: Object, required: true }
});

defineEmits(['cancel', 'confirm']);

const showPayPicker = ref(false);
const showCheckInPicker = ref(false);

const payMethodText = computed(() => {
  const opt = props.dictOptions.payMethod.find(o => o.value === props.form.payMethod);
  return opt ? (opt.text || opt.label) : props.form.payMethod;
});

const onConfirmPay = ({ selectedOptions }) => {
  props.form.payMethod = selectedOptions[0].value;
  showPayPicker.value = false;
};

const onConfirmCheckIn = ({ selectedValues }) => {
  props.form.checkInTime = selectedValues.join('-');
  showCheckInPicker.value = false;
};
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.publish-module {
  min-height: 100vh;
  background: $background-color;
  padding: 12px 0 40px;
}

.form-group {
  margin-top: 12px !important;
  background: #fff;

  .group-header {
    display: flex;
    align-items: center;
    font-size: 14px;
    font-weight: 600;
    color: #333;
    padding: 0 4px 8px;
  }
}

.business-tip {
  padding: 16px 24px;
  font-size: 12px;
  color: #999;
  line-height: 1.6;
}

:deep(.field-label) { font-weight: 500; color: $text-color; }
.unit { font-size: 13px; color: #999; }
</style>