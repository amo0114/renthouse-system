<template>
  <div class="publish-module">
    <van-nav-bar
      title="填写房源规格"
      left-text="取消"
      right-text="保存"
      fixed
      placeholder
      @click-left="$emit('cancel')"
      @click-right="$emit('confirm')"
    />

    <div class="module-content">
      <!-- Layout Card -->
      <div class="room-config-card inset-card">
        <div class="card-header">
          <div class="label-group">
            <span class="label">房屋户型</span>
          </div>
          <span class="preview" :class="{ empty: !isRoomConfigSet }">{{ roomPreview }}</span>
        </div>
        
        <div class="quick-tags">
          <button 
            v-for="tag in ['1室1厅1卫', '2室1厅1卫', '3室1厅1卫', '3室2厅2卫']" 
            :key="tag"
            type="button"
            class="tag-btn"
            @click="setRoomConfigByStr(tag)"
          >
            {{ tag }}
          </button>
        </div>

        <div class="stepper-group">
          <div class="stepper-item">
            <span class="sub-label">卧室</span>
            <div class="stepper-wrapper">
              <template v-if="form.roomNum === null">
                <div class="unconfigured-trigger" @click="form.roomNum = 1">
                  <span>点击配置</span>
                  <van-icon name="plus" />
                </div>
              </template>
              <van-stepper v-else v-model="form.roomNum" min="1" max="10" integer theme="round" button-size="22" disable-input />
            </div>
          </div>

          <div class="stepper-item">
            <span class="sub-label">客厅</span>
            <div class="stepper-wrapper">
              <template v-if="form.hallNum === null">
                <div class="unconfigured-trigger" @click="form.hallNum = 0">
                  <span>点击配置</span>
                  <van-icon name="plus" />
                </div>
              </template>
              <van-stepper v-else v-model="form.hallNum" min="0" max="5" integer theme="round" button-size="22" disable-input />
            </div>
          </div>

          <div class="stepper-item">
            <span class="sub-label">卫生间</span>
            <div class="stepper-wrapper">
              <template v-if="form.toiletNum === null">
                <div class="unconfigured-trigger" @click="form.toiletNum = 1">
                  <span>点击配置</span>
                  <van-icon name="plus" />
                </div>
              </template>
              <van-stepper v-else v-model="form.toiletNum" min="1" max="5" integer theme="round" button-size="22" disable-input />
            </div>
          </div>
        </div>
      </div>

      <van-cell-group inset class="form-group" style="margin-top: 12px;">
        <template #title>
          <div class="group-header">
            <span>面积与楼层</span>
          </div>
        </template>
        <van-field
          v-model="form.area"
          type="number"
          label="建筑面积"
          placeholder="填入平米数"
          required
          label-class="field-label"
        >
          <template #right-icon><span class="unit">㎡</span></template>
        </van-field>

        <van-field label="所在楼层" required label-class="field-label">
          <template #input>
            <div class="floor-inputs">
              <input v-model="form.floor" type="number" placeholder="所在层" class="floor-input" />
              <span class="separator">/</span>
              <input v-model="form.totalFloor" type="number" placeholder="总层数" class="floor-input" />
            </div>
          </template>
        </van-field>

        <van-field label="房屋朝向" required label-class="field-label">
          <template #input>
            <div class="tags-wrapper">
              <button
                v-for="item in dictOptions.orientation"
                :key="item.value"
                type="button"
                :class="['tag-btn', { active: form.orientation === item.value }]"
                @click="form.orientation = item.value"
              >
                {{ item.label }}
              </button>
            </div>
          </template>
        </van-field>

        <van-field
          v-model="decorationText"
          is-link
          readonly
          label="装修情况"
          placeholder="点击选择"
          @click="showDecorationPicker = true"
          required
          label-class="field-label"
        />

        <van-field
          v-model="form.buildYear"
          type="digit"
          label="建造年份"
          placeholder="例如：2010"
          required
          label-class="field-label"
        />
      </van-cell-group>
      
      <div class="business-tip">
        <p>注：朝向和楼层是租客筛选房源时的重要条件，请如实填写。</p>
      </div>
    </div>

    <van-popup v-model:show="showDecorationPicker" position="bottom" round>
      <van-picker
        :columns="dictOptions.decoration"
        @confirm="onConfirmDecoration"
        @cancel="showDecorationPicker = false"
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

const showDecorationPicker = ref(false);

const isRoomConfigSet = computed(() => {
  return props.form.roomNum !== null && props.form.hallNum !== null && props.form.toiletNum !== null;
});

const roomPreview = computed(() => {
  if (!isRoomConfigSet.value) return '未配置';
  return `${props.form.roomNum}室${props.form.hallNum}厅${props.form.toiletNum}卫`;
});

const decorationText = computed(() => {
  const opt = props.dictOptions.decoration.find(o => o.value === props.form.decoration);
  return opt ? (opt.text || opt.label) : props.form.decoration;
});

const setRoomConfigByStr = (str) => {
  const match = str.match(/(\d+)室(\d+)厅(\d+)卫/);
  if (match) {
    props.form.roomNum = Number(match[1]);
    props.form.hallNum = Number(match[2]);
    props.form.toiletNum = Number(match[3]);
  }
};

const onConfirmDecoration = ({ selectedOptions }) => {
  props.form.decoration = selectedOptions[0].value;
  showDecorationPicker.value = false;
};
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.publish-module {
  min-height: 100vh;
  background: $background-color;
  padding-bottom: 30px;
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

.inset-card {
  background: #fff;
  margin: 12px 16px 0;
  padding: 16px;
  border-radius: $border-radius-md;
}

.room-config-card {
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 16px;
    .label-group {
      display: flex; align-items: center; gap: 6px;
      .label { font-size: 14px; color: #333; font-weight: 600; }
    }
    .preview { 
      font-size: 14px; color: $primary-color; font-weight: 600;
      &.empty { color: #ccc; font-weight: 400; }
    }
  }
  .quick-tags {
    display: flex; gap: 8px; margin-bottom: 16px; overflow-x: auto; padding-bottom: 4px;
    &::-webkit-scrollbar { display: none; }
    .tag-btn {
      flex-shrink: 0;
      padding: 6px 12px; background: #f5f5f5; border-radius: 4px;
      font-size: 12px; color: #666; border: none;
      &:active { background: #eee; }
    }
  }
  .stepper-group {
    display: flex; flex-direction: column; gap: 12px;
    background: #f9f9f9; padding: 12px; border-radius: 4px;
    .stepper-item {
      display: flex; justify-content: space-between; align-items: center;
      .sub-label { font-size: 14px; color: #666; }
      
      .unconfigured-trigger {
        background: #fff;
        border: 1px solid #ddd;
        padding: 4px 12px;
        border-radius: 100px;
        color: $primary-color;
        font-size: 13px;
        display: flex;
        align-items: center;
        gap: 4px;
        cursor: pointer;
      }
    }
  }
}

.business-tip {
  padding: 16px;
  font-size: 12px;
  color: #999;
  line-height: 1.5;
}

.floor-inputs {
  display: flex; align-items: center; gap: 8px;
  .floor-input {
    width: 70px; height: 32px; border: 1px solid #eee; background: #f8f9fa;
    border-radius: 4px; text-align: center; font-size: 14px; color: #333;
  }
  .separator { color: #ccc; }
}

.tags-wrapper {
  display: flex; flex-wrap: wrap; gap: 8px;
  .tag-btn {
    padding: 6px 14px; background: #f5f5f5; border-radius: 4px;
    font-size: 12px; color: #666; border: 1px solid transparent;
    &.active { background: $primary-color-bg; color: $primary-color; border-color: $primary-color; }
  }
}

:deep(.field-label) { font-weight: 500; color: $text-color; }
.unit { font-size: 13px; color: #999; }
</style>