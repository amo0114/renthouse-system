<template>
  <div class="publish-module">
    <van-nav-bar
      title="完善房源亮点"
      left-text="取消"
      right-text="确定"
      fixed
      placeholder
      @click-left="$emit('cancel')"
      @click-right="$emit('confirm')"
    />

    <div class="module-content">
      <van-cell-group inset title="房源照片 (多图展示)" style="padding-bottom: 12px;">
        <div class="media-upload-container">
          <van-uploader
            v-model="internalFileList"
            :after-read="onAfterRead"
            :before-delete="onDelete"
            multiple
            :max-count="9"
          >
            <template #preview-cover="{ index }">
              <div class="cover-tag" v-if="internalFileList[index].isCover">封面</div>
              <div class="set-cover-btn" v-else @click.stop="onSetCover(index)">设为封面</div>
            </template>
          </van-uploader>
        </div>
        <div class="upload-tips">
          <van-icon name="info-o" />
          建议上传 5-9 张照片，包含客厅、卧室、厨卫。
        </div>
      </van-cell-group>

      <van-cell-group inset title="配套设施" style="margin-top: 12px; padding: 12px 16px;">
        <div class="tags-wrapper">
          <button
            v-for="item in dictOptions.facility"
            :key="item.value"
            type="button"
            :class="['tag-btn', { active: form.facilities.includes(item.value) }]"
            @click="toggleFacility(item.value)"
          >
            {{ item.label }}
          </button>
        </div>
      </van-cell-group>

      <van-cell-group inset title="房源详述" style="margin-top: 12px;">
        <van-field
          v-model="form.description"
          type="textarea"
          placeholder="介绍一下房源的亮点、周边配套、交通状况等..."
          rows="4"
          autosize
          maxlength="2000"
          show-word-limit
        />
      </van-cell-group>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  form: { type: Object, required: true },
  dictOptions: { type: Object, required: true },
  fileList: { type: Array, required: true }
});

const emit = defineEmits(['cancel', 'confirm', 'afterRead', 'deleteImage', 'setCover', 'update:fileList']);

const internalFileList = computed({
  get: () => props.fileList,
  set: (val) => emit('update:fileList', val)
});

const onAfterRead = (file) => emit('afterRead', file);
const onDelete = (file, detail) => {
  emit('deleteImage', detail.index);
  return true;
};
const onSetCover = (index) => emit('setCover', index);

const toggleFacility = (val) => {
  const index = props.form.facilities.indexOf(val);
  if (index > -1) {
    props.form.facilities.splice(index, 1);
  } else {
    props.form.facilities.push(val);
  }
};
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.publish-module {
  min-height: 100vh;
  background: $background-color;
}

.media-upload-container { padding: 10px 16px; }

.cover-tag {
  position: absolute; top: 0; left: 0; background: $primary-color;
  color: #fff; font-size: 10px; padding: 2px 6px; border-bottom-right-radius: 4px;
}

.set-cover-btn {
  position: absolute; bottom: 0; left: 0; right: 0; background: rgba(0,0,0,0.5);
  color: #fff; font-size: 10px; text-align: center; padding: 2px 0;
}

.upload-tips {
  padding: 0 16px 12px; font-size: 11px; color: #999; display: flex;
  align-items: center; gap: 4px;
}

.tags-wrapper {
  display: flex; flex-wrap: wrap; gap: 8px;
  .tag-btn {
    padding: 4px 12px; background: #f5f5f5; border-radius: $border-radius-sm;
    font-size: 12px; color: $text-color-secondary; border: 1px solid transparent;
    &.active { background: $primary-color-bg; color: $primary-color; border-color: $primary-color; }
  }
}
</style>
