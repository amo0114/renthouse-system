<template>
  <div class="publish-preview">
    <div class="preview-header">发布效果预览</div>

    <div class="preview-card inset-card">
      <div class="house-cover">
        <img v-if="form.coverUrl" :src="form.coverUrl" alt="cover" />
        <div v-else class="media-placeholder"><van-icon name="photo-o" /></div>
        <div class="price-tag" v-if="form.rent">¥{{ form.rent }}<span>/月</span></div>
      </div>
      
      <div class="house-info">
        <h3 class="title">{{ form.title || '（标题未填）' }}</h3>
        <div class="tags">
          <van-tag type="primary" plain v-if="form.rentType">{{ form.rentType === 1 ? '整租' : '合租' }}</van-tag>
          <van-tag type="primary" plain v-if="houseTypeLabel">{{ houseTypeLabel }}</van-tag>
          <van-tag type="primary" plain v-if="isRoomConfigSet">{{ roomPreview }}</van-tag>
        </div>
        
        <div class="meta-list">
          <div class="meta-item">
            <span class="label">面积</span>
            <span class="value">{{ form.area || '-' }}㎡</span>
          </div>
          <div class="meta-item">
            <span class="label">朝向</span>
            <span class="value">{{ orientationLabel || '-' }}</span>
          </div>
          <div class="meta-item">
            <span class="label">楼层</span>
            <span class="value">{{ form.floor || '-' }}/{{ form.totalFloor || '-' }}层</span>
          </div>
        </div>

        <div class="location-box">
          <van-icon name="location-o" />
          <span>{{ form.province }}{{ form.city }}{{ form.district }}{{ form.communityName || '（位置未填）' }}</span>
        </div>
      </div>
    </div>

    <van-cell-group inset title="配套设施" style="margin-top: 12px; padding: 12px 16px;" v-if="form.facilities.length">
      <div class="facilities-preview">
        <div v-for="item in facilityLabels" :key="item" class="facility-item">
          <van-icon name="success" color="#16a085" />
          <span>{{ item }}</span>
        </div>
      </div>
    </van-cell-group>

    <van-cell-group inset title="房源描述" style="margin-top: 12px; padding: 12px 16px;">
      <div class="description-preview">
        {{ form.description || '未填写描述内容' }}
      </div>
    </van-cell-group>
  </div>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  form: { type: Object, required: true },
  dictOptions: { type: Object, required: true },
  houseTypeLabel: { type: String, default: '' }
});

const isRoomConfigSet = computed(() => {
  return props.form.roomNum !== null && props.form.hallNum !== null && props.form.toiletNum !== null;
});

const roomPreview = computed(() => {
  return `${props.form.roomNum}室${props.form.hallNum}厅${props.form.toiletNum}卫`;
});

const orientationLabel = computed(() => {
  const opt = props.dictOptions.orientation.find(o => o.value === props.form.orientation);
  return opt ? opt.label : props.form.orientation;
});

const facilityLabels = computed(() => {
  return props.form.facilities.map(val => {
    const opt = props.dictOptions.facility.find(o => o.value === val);
    return opt ? opt.label : val;
  });
});
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.publish-preview {
  padding-bottom: 40px;
  .preview-header {
    padding: 16px 16px 8px;
    font-size: 13px;
    color: #999;
  }
}

.inset-card {
  background: #fff;
  margin: 0 16px;
  border-radius: $border-radius-md;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0,0,0,0.05);
}

.preview-card {
  .house-cover {
    position: relative;
    height: 200px;
    background: #f0f0f0;
    img { width: 100%; height: 100%; object-fit: cover; }
    .media-placeholder {
      height: 100%; display: flex; align-items: center; justify-content: center;
      color: #ccc; font-size: 40px;
    }
    .price-tag {
      position: absolute;
      bottom: 12px;
      right: 12px;
      background: $primary-color;
      color: #fff;
      padding: 4px 12px;
      border-radius: 4px;
      font-size: 18px;
      font-weight: 600;
      span { font-size: 12px; font-weight: normal; margin-left: 2px; }
    }
  }
  
  .house-info {
    padding: 16px;
    .title { margin: 0 0 8px; font-size: 16px; color: $text-color; }
    .tags { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 12px; }
    
    .meta-list {
      display: flex;
      justify-content: space-between;
      border-top: 1px solid #f5f5f5;
      border-bottom: 1px solid #f5f5f5;
      padding: 12px 0;
      margin-bottom: 12px;
      
      .meta-item {
        display: flex;
        flex-direction: column;
        align-items: center;
        flex: 1;
        .label { font-size: 11px; color: #999; margin-bottom: 4px; }
        .value { font-size: 14px; color: $text-color; font-weight: 500; }
        &:not(:last-child) { border-right: 1px solid #f5f5f5; }
      }
    }
    
    .location-box {
      display: flex;
      align-items: center;
      gap: 4px;
      font-size: 12px;
      color: $text-color-secondary;
    }
  }
}

.facilities-preview {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  .facility-item {
    display: flex;
    align-items: center;
    gap: 4px;
    font-size: 13px;
    color: $text-color;
  }
}

.description-preview {
  font-size: 14px;
  color: $text-color-secondary;
  line-height: 1.6;
  white-space: pre-wrap;
}
</style>