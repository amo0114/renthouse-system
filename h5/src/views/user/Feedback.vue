<template>
  <div class="feedback-page">
    <van-nav-bar
      title="意见反馈"
      left-arrow
      @click-left="$router.back()"
      fixed
      placeholder
    />

    <div class="form-container">
      <van-form @submit="onSubmit">
        <!-- 问题类型 -->
        <div class="section-title">反馈问题类型</div>
        <van-cell-group inset>
          <van-field name="type">
            <template #input>
              <van-radio-group v-model="feedbackType" direction="horizontal" class="type-radio-group">
                <van-radio name="bug" shape="square">功能异常</van-radio>
                <van-radio name="suggestion" shape="square">产品建议</van-radio>
                <van-radio name="service" shape="square">服务投诉</van-radio>
                <van-radio name="other" shape="square">其他问题</van-radio>
              </van-radio-group>
            </template>
          </van-field>
        </van-cell-group>

        <!-- 问题描述 -->
        <div class="section-title">问题描述与建议</div>
        <van-cell-group inset>
          <van-field
            v-model="description"
            name="description"
            type="textarea"
            rows="4"
            autosize
            maxlength="300"
            show-word-limit
            placeholder="请详细描述您遇到的问题或建议，我们将尽快为您解决..."
            :rules="[{ required: true, message: '请填写反馈内容' }]"
          />
        </van-cell-group>

        <!-- 补充截图 -->
        <div class="section-title">补充截图（选填）</div>
        <van-cell-group inset>
          <div class="upload-wrapper">
            <van-uploader 
              v-model="fileList" 
              multiple 
              :max-count="3" 
              upload-text="上传图片"
            />
          </div>
        </van-cell-group>

        <!-- 联系方式 -->
        <div class="section-title">联系方式（选填）</div>
        <van-cell-group inset>
          <van-field
            v-model="contact"
            name="contact"
            placeholder="留下手机号或邮箱，方便我们向您反馈处理结果"
          />
        </van-cell-group>

        <!-- 提交按钮 -->
        <div class="submit-btn-wrapper">
          <van-button 
            round 
            block 
            type="primary" 
            native-type="submit" 
            :loading="submitting"
          >
            提交反馈
          </van-button>
        </div>
      </van-form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { showToast, showSuccessToast } from 'vant';

const router = useRouter();

const feedbackType = ref('bug');
const description = ref('');
const fileList = ref([]);
const contact = ref('');
const submitting = ref(false);

const onSubmit = (values) => {
  submitting.value = true;
  
  // 模拟网络请求
  setTimeout(() => {
    submitting.value = false;
    showSuccessToast('感谢您的反馈！');
    setTimeout(() => {
      router.back();
    }, 1500);
  }, 800);
};
</script>

<style lang="scss" scoped>
@import '@/styles/variables.scss';

.feedback-page {
  min-height: 100vh;
  background-color: $background-color;
  padding-bottom: 24px;
}

.form-container {
  padding-top: 12px;
}

.section-title {
  padding: 16px 16px 8px;
  font-size: 13px;
  color: $text-color-secondary;
}

.type-radio-group {
  gap: 16px 20px;
  
  :deep(.van-radio) {
    margin-right: 0;
  }
}

.upload-wrapper {
  padding: 16px;
  background: $background-color-light;
}

.submit-btn-wrapper {
  margin: 32px 16px;
}
</style>