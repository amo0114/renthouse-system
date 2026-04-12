<template>
  <div class="publish-summary">
    <div class="summary-card">
      <div class="status-section">
        <h2 class="title">{{ progress === 100 ? '房源信息已填完' : '先把房源基本信息填好' }}</h2>
        <p class="subtitle" v-if="progress < 100">信息填得越全，租客越容易直接判断</p>
        
        <div class="progress-bar-box">
          <div class="track">
            <div class="fill" :style="{ width: progress + '%' }"></div>
          </div>
          <div class="info">
            <span class="pct">{{ progress }}% <small>已填写</small></span>
            <span class="save-status">
              <template v-if="isEdit">
                <van-icon name="info-o" /> 提交后正式生效
              </template>
              <template v-else-if="isSaving">
                <van-loading size="12px" type="spinner" /> 正在保存...
              </template>
              <template v-else-if="isPending">
                <van-icon name="clock-o" /> 等待保存...
              </template>
              <template v-else-if="hasDraft">
                <van-icon name="passed" /> 内容已自动保存
              </template>
              <template v-else>
                <van-icon name="edit" /> 填写内容会自动保存
              </template>
            </span>
          </div>
        </div>

        <!-- Next Step CTA -->
        <div class="next-step" v-if="progress < 100 && nextIncompleteTask" @click="$emit('edit', nextIncompleteTask.key)">
          <div class="step-btn">
            <span>继续填写: {{ nextIncompleteTask.title }}</span>
            <van-icon name="arrow" />
          </div>
        </div>
      </div>
      
      <!-- 预览小卡 -->
      <div class="preview-card" @click="$emit('preview')">
        <div class="preview-media">
          <img v-if="form.coverUrl" :src="form.coverUrl" class="cover" />
          <div v-else class="media-placeholder">
            <van-icon name="photo-o" />
          </div>
        </div>
        <div class="preview-content">
          <div class="preview-title van-ellipsis">{{ form.title || '（标题未填写）' }}</div>
          <div class="preview-meta">
            <span class="price" v-if="form.rent">¥{{ form.rent }}<small>/月</small></span>
            <span class="price-placeholder" v-else>未填租金</span>
            <div class="tags">
               <van-tag color="#f5f5f5" text-color="#666" size="mini" v-if="form.rentType">{{ form.rentType === 1 ? '整租' : '合租' }}</van-tag>
               <van-tag color="#f5f5f5" text-color="#666" size="mini" v-if="houseTypeLabel">{{ houseTypeLabel }}</van-tag>
            </div>
          </div>
        </div>
        <div class="preview-entry">
          <span>效果预览</span>
          <van-icon name="arrow" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  form: { type: Object, required: true },
  progress: { type: Number, default: 0 },
  houseTypeLabel: { type: String, default: '' },
  isEdit: { type: Boolean, default: false },
  nextIncompleteTask: { type: Object, default: null },
  isSaving: { type: Boolean, default: false },
  isPending: { type: Boolean, default: false },
  hasDraft: { type: Boolean, default: false }
});

defineEmits(['preview', 'edit']);
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.publish-summary {
  padding: 12px 16px;
  background: #fff;
}

.summary-card {
  background: #fff;
  border-radius: $border-radius-lg;
  padding: 16px;
  border: 1px solid #f0f0f0;
  
  .status-section {
    margin-bottom: 16px;
    
    .title { 
      font-size: 17px; 
      color: $text-color; 
      margin: 0; 
      font-weight: 600;
    }
    
    .subtitle { 
      font-size: 13px; 
      color: #999; 
      margin: 6px 0 16px; 
    }
    
    .progress-bar-box {
      margin-bottom: 12px;
      .track {
        height: 6px;
        background: #f5f5f5;
        border-radius: 3px;
        overflow: hidden;
        margin-bottom: 8px;
        
        .fill {
          height: 100%;
          background: $primary-color;
          transition: width 0.6s ease;
        }
      }
      
      .info {
        display: flex;
        justify-content: space-between;
        align-items: center;
        
        .pct { 
          font-size: 14px; 
          font-weight: 600; 
          color: $primary-color; 
          small { font-weight: 400; font-size: 12px; color: #999; } 
        }
        .save-status { 
          font-size: 12px; 
          color: #bbb; 
          display: flex; 
          align-items: center; 
          gap: 4px; 
        }
      }
    }

    .next-step {
      margin-top: 16px;
      .step-btn {
        background: $primary-color;
        color: #fff;
        padding: 10px 16px;
        border-radius: $border-radius-md;
        display: flex;
        justify-content: space-between;
        align-items: center;
        font-weight: 500;
        font-size: 14px;
        cursor: pointer;
        
        &:active { opacity: 0.8; }
      }
    }
  }
}

.preview-card {
  display: flex;
  align-items: center;
  background: #f9f9f9;
  padding: 8px;
  border-radius: $border-radius-md;
  gap: 10px;
  cursor: pointer;
  
  &:active { background: #f0f0f0; }

  .preview-media {
    width: 52px; 
    height: 52px; 
    border-radius: 4px; 
    overflow: hidden; 
    background: #eee;
    flex-shrink: 0;
    
    .cover { width: 100%; height: 100%; object-fit: cover; }
    .media-placeholder { 
      width: 100%; height: 100%; display: flex; 
      align-items: center; justify-content: center; 
      color: #ccc; font-size: 20px; 
    }
  }

  .preview-content {
    flex: 1; 
    overflow: hidden;
    
    .preview-title { 
      font-size: 13px; 
      font-weight: 500; 
      color: $text-color; 
      margin-bottom: 2px; 
    }
    
    .preview-meta {
      display: flex;
      align-items: center;
      gap: 8px;
      
      .price { 
        color: $danger-color; 
        font-weight: 600; 
        font-size: 14px; 
        small { font-size: 11px; font-weight: 400; } 
      }
      .price-placeholder { font-size: 12px; color: #ccc; }
      .tags { display: flex; gap: 4px; }
    }
  }
  
  .preview-entry { 
    font-size: 12px;
    color: #999;
    display: flex;
    align-items: center;
    gap: 2px;
  }
}
</style>