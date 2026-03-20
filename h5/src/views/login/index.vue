<template>
  <div class="login-page">
    <div class="login-bg">
      <div class="bg-overlay"></div>
    </div>
    
    <div class="login-container">
      <div class="brand-area">
        <div class="logo">
          <van-icon name="wap-home" size="40" color="#fff" />
        </div>
        <h1>安居好房</h1>
        <p>找到属于你的温馨角落</p>
      </div>

      <div class="form-card">
        <div class="card-header">
          <h2>欢迎回来</h2>
          <span class="subtitle">请登录您的账号</span>
        </div>

        <van-form @submit="onSubmit">
          <div class="input-group">
            <van-field
              v-model="form.username"
              name="username"
              placeholder="请输入用户名"
              :rules="[{ required: true, message: '请输入用户名' }]"
              autocomplete="off"
            >
              <template #left-icon>
                <van-icon name="manager" class="field-icon" />
              </template>
            </van-field>
          </div>

          <div class="input-group">
            <van-field
              v-model="form.password"
              type="password"
              name="password"
              placeholder="请输入密码"
              :rules="[{ required: true, message: '请输入密码' }]"
              autocomplete="off"
            >
              <template #left-icon>
                <van-icon name="lock" class="field-icon" />
              </template>
            </van-field>
          </div>

          <div class="action-bar">
            <span class="forgot-pwd">忘记密码?</span>
          </div>

          <div class="btn-group">
            <van-button 
              round 
              block 
              type="primary" 
              native-type="submit" 
              :loading="loading"
              class="submit-btn"
            >
              立即登录
            </van-button>
            
            <div class="register-link" @click="goRegister">
              还没有账号？<span>去注册</span>
            </div>
          </div>
        </van-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { showToast } from 'vant'
import { useUserStore } from '@/stores/user'
import { login } from '@/api/auth'
import { initWebSocket } from '@/utils/websocket'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const loading = ref(false)
const form = ref({
  username: '',
  password: '',
})

const onSubmit = async () => {
  loading.value = true
  try {
    const res = await login(form.value)
    // 确保 user 存在
    const userData = res.data.userInfo || {}; 
    userStore.setLoginInfo(res.data.token, userData)
    
    // 初始化 WebSocket
    initWebSocket()
    
    showToast({
      message: '登录成功',
      icon: 'success'
    })

    // 跳转到之前的页面或首页
    const redirect = route.query.redirect || '/home'
    router.replace(redirect)
  } catch (error) {
    console.error('登录失败:', error)
    const errorMessage = error?.response?.data?.message || error?.message || '登录失败，请检查账号密码'
    showToast(errorMessage)
  } finally {
    loading.value = false
  }
}

const goRegister = () => {
  router.push('/register')
}
</script>

<style lang="scss" scoped>
/* 使用全局 CSS 变量，便于主题定制 */
.login-page {
  --primary-color: #{$primary-color};
  --primary-dark: #{$primary-color-dark};
  --text-main: #{$text-color};
  --text-light: #{$text-color-secondary};
  --bg-input: #{$background-color};
  --radius-card: 24px;
  --radius-input: 12px;

  position: relative;
  min-height: 100vh;
  overflow: hidden;
  font-family: -apple-system, BlinkMacSystemFont, "PingFang SC", "Helvetica Neue", sans-serif;
}

/* 背景图层 */
.login-bg {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 60%;
  /* 使用品牌渐变替代外链图片，避免首屏额外网络请求 */
  background: linear-gradient(135deg, var(--primary-color) 0%, var(--primary-color-light) 50%, var(--primary-color) 100%);
  z-index: 0;
}

.bg-overlay {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: linear-gradient(180deg, rgba(22, 160, 133, 0.4) 0%, rgba(22, 160, 133, 0.8) 100%);
  backdrop-filter: blur(2px);
}

.login-container {
  position: relative;
  z-index: 1;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  /* 修改布局方式，防止重叠 */
  justify-content: space-between; 
}

.brand-area {
  /* 移除绝对定位，改用 Flex 布局占据剩余空间 */
  position: relative; 
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  width: 100%;
  color: #fff;
  animation: fadeSlideDown 0.8s ease-out;
  padding: 40px 0; /* 增加上下缓冲 */

  .logo {
    width: 70px;
    height: 70px;
    background: rgba(255, 255, 255, 0.2);
    border-radius: 20px;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 16px; /* 修改 margin */
    backdrop-filter: blur(4px);
    border: 1px solid rgba(255, 255, 255, 0.3);
  }

  h1 {
    font-size: 28px;
    font-weight: 600;
    margin-bottom: 8px;
    text-shadow: 0 2px 4px rgba(0,0,0,0.1);
  }

  p {
    font-size: 14px;
    opacity: 0.9;
    letter-spacing: 1px;
  }
}

.form-card {
  /* 防止表单被压缩 */
  flex-shrink: 0; 
  background: #fff;
  border-radius: var(--radius-card) var(--radius-card) 0 0;
  padding: 32px 24px 40px;
  box-shadow: 0 -4px 24px rgba(0, 0, 0, 0.06);
  animation: slideUp 0.5s cubic-bezier(0.16, 1, 0.3, 1);
  
  /* 适配大屏 */
  @media (min-width: 600px) {
    margin: 0 20px 20px;
    border-radius: var(--radius-card);
  }
}

.card-header {
  margin-bottom: 24px;
  
  h2 {
    font-size: 24px;
    color: var(--text-main);
    margin-bottom: 6px;
  }
  
  .subtitle {
    font-size: 14px;
    color: var(--text-light);
  }
}

.input-group {
  margin-bottom: 16px;
  background: var(--bg-input);
  border-radius: var(--radius-input);
  overflow: hidden;
  transition: all 0.3s;
  border: 1px solid transparent;

  &:focus-within {
    background: #fff;
    border-color: var(--primary-color);
    box-shadow: 0 0 0 2px rgba(22, 160, 133, 0.1);
  }
}

.field-icon {
  font-size: 18px;
  color: var(--text-light);
  margin-right: 4px;
}

:deep(.van-field) {
  background: transparent;
  padding: 16px;
  
  input {
    font-size: 16px;
  }
}

.action-bar {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 24px;
  
  .forgot-pwd {
    font-size: 12px;
    color: var(--text-light);
    padding: 4px 0;
  }
}

.submit-btn {
  height: 48px;
  font-size: 16px;
  font-weight: 600;
  background: linear-gradient(135deg, var(--primary-color) 0%, var(--primary-dark) 100%);
  border: none;
  box-shadow: 0 4px 12px rgba(22, 160, 133, 0.3);
  transition: transform 0.15s;
  
  &:active {
    transform: scale(0.98);
  }
}

.register-link {
  text-align: center;
  margin-top: 20px;
  font-size: 14px;
  color: var(--text-light);
  
  span {
    color: var(--primary-color);
    font-weight: 600;
    margin-left: 4px;
    cursor: pointer;
  }
}

/* 动画定义 */
@keyframes fadeSlideDown {
  from {
    opacity: 0;
    transform: translateY(-20px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes slideUp {
  from {
    transform: translateY(100%);
  }
  to {
    transform: translateY(0);
  }
}
</style>