<template>
  <div class="publish-module">
    <van-nav-bar
      title="填写基础信息"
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
            <span>封面图与标题</span>
          </div>
        </template>
        
        <div class="uploader-section">
          <van-uploader
            v-model="fileList"
            :after-read="onAfterRead"
            :max-count="1"
            class="cover-uploader"
          >
            <div class="uploader-trigger" v-if="fileList.length === 0">
              <van-icon name="plus" class="add-icon" />
              <p>点此上传封面图</p>
              <small>建议用客厅、卧室或采光最好的照片</small>
            </div>
          </van-uploader>
        </div>

        <van-field label="租赁方式" required label-class="field-label">
          <template #input>
            <van-radio-group v-model="form.rentType" direction="horizontal" @change="autoGenTitle">
              <van-radio :name="1">整租</van-radio>
              <van-radio :name="2">合租</van-radio>
            </van-radio-group>
          </template>
        </van-field>

        <van-field label="房屋类型" required label-class="field-label">
          <template #input>
            <van-radio-group v-model="form.houseType" direction="horizontal">
              <van-radio :name="1">住宅</van-radio>
              <van-radio :name="2">公寓</van-radio>
              <van-radio :name="3">别墅</van-radio>
            </van-radio-group>
          </template>
        </van-field>

        <van-field
          v-model="form.title"
          label="房源标题"
          placeholder="建议包含小区名或商圈名"
          required
          maxlength="100"
          show-word-limit
          label-class="field-label"
        />
        <van-field
          v-model="form.rent"
          type="digit"
          label="月租金"
          placeholder="请填写租客实际看到的价格"
          required
          label-class="field-label"
        >
          <template #right-icon>
            <span class="unit">元/月</span>
          </template>
        </van-field>
      </van-cell-group>

      <van-cell-group inset class="form-group location-group">
        <template #title>
          <div class="group-header">
            <span>地理位置</span>
          </div>
        </template>
        <van-field
          v-model="regionText"
          is-link
          readonly
          label="所在地区"
          placeholder="请选择省市区"
          @click="showAreaPicker = true"
          required
          label-class="field-label"
        />
        <van-field
          v-model="form.communityName"
          label="小区名称"
          placeholder="例如：万科星园"
          required
          label-class="field-label"
          @update:model-value="onCommunityChange"
        />
        <van-field
          v-model="form.address"
          label="详细地址"
          placeholder="几号楼/单元/门牌号"
          required
          label-class="field-label"
        />
      </van-cell-group>
    </div>

    <van-popup v-model:show="showAreaPicker" position="bottom" round>
      <van-area
        :area-list="areaList"
        :value="form.districtAdcode"
        @confirm="onConfirmArea"
        @cancel="showAreaPicker = false"
      />
    </van-popup>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import { areaList } from '@vant/area-data';
import { buildCoverFileList } from '../composables/publishUploadState.js';

const props = defineProps({
  form: { type: Object, required: true }
});

const emit = defineEmits(['cancel', 'confirm', 'afterRead']);

const showAreaPicker = ref(false);

const fileList = ref(buildCoverFileList(props.form.coverUrl));

watch(
  () => props.form.coverUrl,
  (coverUrl) => {
    fileList.value = buildCoverFileList(coverUrl);
  }
);

const regionText = computed(() => {
  if (!props.form.province) return '';
  return `${props.form.province}/${props.form.city}/${props.form.district}`;
});

const onConfirmArea = ({ selectedOptions }) => {
  props.form.province = selectedOptions[0]?.text;
  props.form.city = selectedOptions[1]?.text;
  props.form.cityAdcode = selectedOptions[1]?.value;
  props.form.district = selectedOptions[2]?.text;
  props.form.districtAdcode = selectedOptions[2]?.value;
  showAreaPicker.value = false;
  autoGenTitle();
};

const onCommunityChange = () => {
  autoGenTitle();
};

const autoGenTitle = () => {
  if (!props.form.title && props.form.communityName && props.form.rentType !== null) {
    const typeLabel = props.form.rentType === 1 ? '整租' : '合租';
    props.form.title = `${typeLabel} · ${props.form.communityName}`;
  }
};

const onAfterRead = (file) => {
  emit('afterRead', file);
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
  overflow: hidden;
  
  &.location-group { margin-top: 16px !important; }

  .group-header {
    display: flex;
    align-items: center;
    font-size: 14px;
    font-weight: 600;
    color: #333;
    padding: 0 4px 8px;
  }
}

.uploader-section {
  padding: 20px 16px;
  display: flex;
  justify-content: center;
  
  .uploader-trigger {
    width: 280px; 
    height: 160px;
    background: #f8f9fa;
    border: 1px dashed #ddd;
    border-radius: $border-radius-md;
    display: flex; 
    flex-direction: column; 
    align-items: center; 
    justify-content: center;
    color: #999;
    
    .add-icon { font-size: 28px; margin-bottom: 8px; color: #ccc; }
    p { font-size: 14px; margin: 0; color: #666; }
    small { font-size: 12px; color: #999; margin-top: 6px; }
  }
}

:deep(.field-label) {
  font-weight: 500;
  color: $text-color;
}

.unit {
  font-size: 13px;
  color: #999;
  margin-left: 4px;
}
</style>
