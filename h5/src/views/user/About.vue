<template>
  <div class="about-page">
    <van-nav-bar
      title="关于我们"
      left-arrow
      @click-left="$router.back()"
      fixed
      placeholder
      :border="false"
      class="transparent-nav"
    />

    <div class="brand-header">
      <div class="logo-box">
        <van-icon name="wap-home-o" size="48" color="#ffffff" />
      </div>
      <h1 class="brand-name">房屋租赁管理平台</h1>
      <van-tag type="primary" plain round class="version-tag">Version 1.0.0</van-tag>
    </div>

    <div class="links-section">
      <van-cell-group inset>
        <van-cell title="功能介绍" is-link @click="showFeatureToast" />
        <van-cell title="用户服务协议" is-link @click="showLegalToast('协议')" />
        <van-cell title="隐私保护政策" is-link @click="showLegalToast('政策')" />
        <van-cell title="证照与资质" is-link @click="showLegalToast('资质')" />
      </van-cell-group>
    </div>

    <div class="footer-copyright">
      <p>房屋租赁管理平台 版权所有</p>
      <p>Copyright © 2026 RentHouse. All Rights Reserved.</p>
    </div>
  </div>
</template>

<script setup>
import { showToast } from 'vant';

const showFeatureToast = () => {
  showToast('致力于提供真实、透明、高效的在线房屋租赁服务。');
};

const showLegalToast = (type) => {
  showToast(`正在加载${type}文档...`);
};
</script>

<style lang="scss" scoped>
@import '@/styles/variables.scss';

.about-page {
  min-height: 100vh;
  background-color: $background-color;
  display: flex;
  flex-direction: column;
}

.transparent-nav {
  background-color: transparent;
  :deep(.van-nav-bar__title), :deep(.van-icon) {
    color: $text-color;
  }
}

.brand-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 40px 0 32px;
  
  .logo-box {
    width: 88px;
    height: 88px;
    background: linear-gradient(135deg, $primary-color-light, $primary-color);
    border-radius: 24px;
    display: flex;
    align-items: center;
    justify-content: center;
    box-shadow: 0 8px 24px rgba($primary-color, 0.25);
    margin-bottom: 20px;
  }
  
  .brand-name {
    font-size: 22px;
    font-weight: bold;
    color: $text-color;
    margin-bottom: 8px;
  }

  .version-tag {
    font-family: monospace;
  }
}

.links-section {
  flex: 1;
}

.footer-copyright {
  padding: 40px 20px 24px;
  text-align: center;
  
  p {
    font-size: 12px;
    color: $text-color-placeholder;
    line-height: 1.6;
    transform: scale(0.9); /* slight trick to get even smaller text smoothly */
  }
}
</style>