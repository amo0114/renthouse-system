<template>
  <div class="card more-info-card">
    <div class="card-header" @click="toggle">
      <div class="header-left">
        <span class="title">更多信息</span>
        <div class="summary" v-show="!isExpanded">
          <span class="summary-text">{{ detail.contactName }} · {{ detail.contactPhone }}</span>
          <span class="badge" v-if="detail.message">留言</span>
          <span class="badge red" v-if="detail.status === 2">已取消</span>
        </div>
      </div>
      <van-icon :name="isExpanded ? 'arrow-up' : 'arrow-down'" class="toggle-icon" />
    </div>

    <div class="card-body" v-show="isExpanded">
      <!-- Cancel Reason -->
      <div class="section-block cancel-block" v-if="detail.status === 2 && detail.cancelReason">
        <div class="block-header">
           <van-icon name="info-o" class="icon" />
           <div class="block-label">取消原因</div>
        </div>
        <div class="block-text">{{ detail.cancelReason }}</div>
      </div>

      <!-- Contact Info -->
      <div class="section-block">
        <div class="info-row">
          <span class="label">联系人</span>
          <span class="value">{{ detail.contactName }}</span>
        </div>
        <div class="info-row">
          <span class="label">联系电话</span>
          <span class="value phone">
              <a :href="`tel:${detail.contactPhone}`" style="color: inherit; text-decoration: none;">{{ detail.contactPhone }}</a>
          </span>
        </div>
        <div class="info-row" v-if="detail.message">
           <span class="label">留言备注</span>
           <span class="value">{{ detail.message }}</span>
        </div>
      </div>

      <!-- Order Info (Weak Footer Style) -->
      <div class="section-block footer-info">
        <div class="info-row small no-divider">
          <span class="label">预约编号</span>
          <span class="value code">{{ detail.appointNo }}</span>
        </div>
        <div class="info-row small no-divider">
          <span class="label">创建时间</span>
          <span class="value">{{ formatDateTime(detail.createTime) }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { formatDateTime } from '@/utils/format';

const props = defineProps({
  detail: {
    type: Object,
    required: true
  }
});

const isExpanded = ref(false);

const toggle = () => {
  isExpanded.value = !isExpanded.value;
};
</script>

<style lang="scss" scoped>
.more-info-card {
  .card-header {
    padding: 20px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    cursor: pointer;
    
    .header-left {
      display: flex;
      flex-direction: column;
      gap: 4px;
      
      .title {
        font-size: 15px;
        font-weight: 600;
        color: var(--primary-text);
      }
      
      .summary {
        display: flex;
        align-items: center;
        gap: 8px;
        
        .summary-text {
          font-size: 13px;
          color: var(--secondary-text);
        }
        
        .badge {
          font-size: 11px;
          padding: 2px 6px;
          border-radius: 4px;
          background: #f2f2f7;
          color: var(--secondary-text);
          
          &.red {
            background: #ffe5e5;
            color: var(--accent-red);
          }
        }
      }
    }
    
    .toggle-icon {
      color: var(--tertiary-text);
      font-size: 16px;
    }
  }

  .card-body {
    border-top: 0.5px solid rgba(0,0,0,0.04);
    
    .section-block {
      &.cancel-block {
        padding: 16px 20px;
        background: rgba(255, 59, 48, 0.04); // Softer background
        position: relative;
        
        .block-header {
           display: flex;
           align-items: center;
           gap: 6px;
           margin-bottom: 6px;
           
           .icon {
             font-size: 14px;
             color: var(--accent-red);
           }
           
           .block-label {
             font-size: 13px;
             font-weight: 600;
             color: var(--accent-red);
           }
        }
        
        .block-text {
          font-size: 14px;
          color: var(--secondary-text);
          line-height: 1.5;
          padding-left: 20px; // Indent to align with text start
        }
      }
      
      &.footer-info {
        padding: 16px 20px 20px;
        background: #f9f9f9;
        
        .info-row.small {
            padding: 4px 0;
            
            .label, .value {
                font-size: 12px;
                color: var(--tertiary-text);
            }
        }
      }
    }
    
    .info-row {
        .value.phone a {
             color: var(--accent-blue);
             text-decoration: none;
        }
        .value.code {
          font-family: "SF Mono", "Menlo", monospace;
          color: var(--tertiary-text);
          font-size: 13px;
        }
    }
  }
}
</style>
