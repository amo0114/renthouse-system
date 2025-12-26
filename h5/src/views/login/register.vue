<template>
  <div class="register-page">
    <div class="register-bg">
      <div class="bg-overlay"></div>
    </div>

    <div class="register-container">
      <!-- 顶部品牌/导航区域 -->
      <div class="header-area">
        <div class="nav-back" @click="router.back()">
          <van-icon name="arrow-left" />
          <span>返回</span>
        </div>
        <div class="brand-text">
          <h1>加入安居</h1>
          <p>开启您的美好居住生活</p>
        </div>
      </div>

      <!-- 注册表单卡片 -->
      <div class="form-card">
        <div class="card-header">
          <h2>创建账号</h2>
          <span class="subtitle">只需几步，轻松注册</span>
        </div>

        <van-form @submit="onSubmit">
          <div class="input-group">
            <van-field
              v-model="form.username"
              name="username"
              placeholder="请输入用户名"
              :rules="[
                { required: true, message: '请输入用户名' },
                { pattern: /^[a-zA-Z0-9_]{4,20}$/, message: '用户名4-20位，字母数字下划线' },
              ]"
            >
              <template #left-icon>
                <van-icon name="manager" class="field-icon" />
              </template>
            </van-field>
          </div>

          <div class="input-group">
            <van-field
              v-model="form.mobile"
              name="mobile"
              type="tel"
              placeholder="请输入手机号"
              :rules="[
                { required: true, message: '请输入手机号' },
                { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确' },
              ]"
            >
              <template #left-icon>
                <van-icon name="phone" class="field-icon" />
              </template>
            </van-field>
          </div>

          <div class="input-group">
            <van-field
              v-model="form.password"
              type="password"
              name="password"
              placeholder="设置密码 (6-20位)"
              :rules="[
                { required: true, message: '请输入密码' },
                { pattern: /^.{6,20}$/, message: '密码长度6-20位' },
              ]"
            >
              <template #left-icon>
                <van-icon name="lock" class="field-icon" />
              </template>
            </van-field>
          </div>

          <div class="input-group">
            <van-field
              v-model="form.confirmPassword"
              type="password"
              name="confirmPassword"
              placeholder="确认密码"
              :rules="[
                { required: true, message: '请确认密码' },
                { validator: checkPassword, message: '两次密码不一致' },
              ]"
            >
              <template #left-icon>
                <van-icon name="checked" class="field-icon" />
              </template>
            </van-field>
          </div>

          <!-- 角色选择优化 -->
          <div class="role-selection">
            <p class="role-label">选择您的身份</p>
            <van-radio-group v-model="form.role" class="role-group">
              <div 
                class="role-card" 
                :class="{ active: form.role === 3 }"
                @click="form.role = 3"
              >
                <van-radio :name="3" class="role-radio">
                  <template #icon="props">
                    <van-icon :name="props.checked ? 'success' : 'circle'" />
                  </template>
                </van-radio>
                <div class="role-content">
                  <span class="role-title">我要租房</span>
                  <span class="role-desc">寻找温馨好房</span>
                </div>
                <van-icon name="friends-o" class="role-icon-bg" />
              </div>

              <div 
                class="role-card" 
                :class="{ active: form.role === 2 }"
                @click="form.role = 2"
              >
                <van-radio :name="2" class="role-radio">
                  <template #icon="props">
                    <van-icon :name="props.checked ? 'success' : 'circle'" />
                  </template>
                </van-radio>
                <div class="role-content">
                  <span class="role-title">我要出租</span>
                  <span class="role-desc">发布闲置房源</span>
                </div>
                <van-icon name="shop-o" class="role-icon-bg" />
              </div>
            </van-radio-group>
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
              立即注册
            </van-button>
          </div>
          
          <div class="login-link" @click="router.push('/login')">
            已有账号？<span>去登录</span>
          </div>
        </van-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { register } from '@/api/auth'

const router = useRouter()
const loading = ref(false)

const form = ref({
  username: '',
  mobile: '',
  password: '',
  confirmPassword: '',
  role: 3,
})

const checkPassword = () => {
  return form.value.password === form.value.confirmPassword
}

const onSubmit = async () => {
  loading.value = true
  try {
    // 确保发送所有字段，包括 confirmPassword (后端需要校验)
    await register(form.value)
    showToast({
      message: '注册成功',
      icon: 'success'
    })
    router.replace('/login')
  } catch (error) {
    console.error('注册失败:', error)
    const errorMessage = error?.response?.data?.message || error?.message || '注册失败，请稍后重试'
    showToast(errorMessage)
  } finally {
    loading.value = false
  }
}
</script>

<style lang="scss" scoped>
.register-page {
  --primary-color: #16a085;
  --primary-dark: #138a72;
  --text-main: #333;
  --text-light: #999;
  --bg-input: #f7f8fa;
  --radius-card: 24px;
  --radius-input: 12px;

  position: relative;
  min-height: 100vh;
  overflow: hidden;
  font-family: -apple-system, BlinkMacSystemFont, "PingFang SC", "Helvetica Neue", sans-serif;
}

/* 背景 */
.register-bg {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 50%;
  background-image: url('https://images.unsplash.com/photo-1560185007-cde436f6a4d0?ixlib=rb-1.2.1&auto=format&fit=crop&w=800&q=80');
  background-size: cover;
  background-position: center;
  z-index: 0;
}

.bg-overlay {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: linear-gradient(180deg, rgba(22, 160, 133, 0.6) 0%, rgba(22, 160, 133, 0.9) 100%);
  backdrop-filter: blur(2px);
}

.register-container {
  position: relative;
  z-index: 1;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.header-area {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 40px 24px;
  color: #fff;
  animation: fadeIn 0.8s ease-out;

  .nav-back {
    position: absolute;
    top: 20px;
    left: 16px;
    display: flex;
    align-items: center;
    font-size: 16px;
    opacity: 0.9;
    cursor: pointer;
  }

  .brand-text {
    margin-top: 20px;
    
    h1 {
      font-size: 32px;
      font-weight: 600;
      margin-bottom: 8px;
    }
    
    p {
      font-size: 14px;
      opacity: 0.9;
      letter-spacing: 1px;
    }
  }
}

.form-card {
  flex-shrink: 0;
  background: #fff;
  border-radius: var(--radius-card) var(--radius-card) 0 0;
  padding: 32px 24px 40px;
  box-shadow: 0 -4px 24px rgba(0, 0, 0, 0.06);
  animation: slideUp 0.5s cubic-bezier(0.16, 1, 0.3, 1);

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
  padding: 14px 16px;
  
  input {
    font-size: 15px;
  }
}

/* 角色选择样式 */
.role-selection {
  margin: 20px 0;
}

.role-label {
  font-size: 14px;
  color: var(--text-light);
  margin-bottom: 12px;
}

.role-group {
  display: flex;
  gap: 12px;
}

.role-card {
  flex: 1;
  position: relative;
  display: flex;
  align-items: center;
  padding: 12px;
  background: var(--bg-input);
  border-radius: 12px;
  border: 1px solid transparent;
  cursor: pointer;
  overflow: hidden;
  transition: all 0.3s;

  &.active {
    background: rgba(22, 160, 133, 0.05);
    border-color: var(--primary-color);
    
    .role-title {
      color: var(--primary-color);
    }
  }

  .role-radio {
    margin-right: 8px;
    z-index: 2;
  }

  .role-content {
    display: flex;
    flex-direction: column;
    z-index: 2;
  }

  .role-title {
    font-size: 14px;
    font-weight: 600;
    color: var(--text-main);
  }

  .role-desc {
    font-size: 10px;
    color: var(--text-light);
    margin-top: 2px;
  }

  .role-icon-bg {
    position: absolute;
    right: -5px;
    bottom: -5px;
    font-size: 40px;
    color: rgba(0,0,0,0.03);
    z-index: 1;
    transform: rotate(-15deg);
  }
}

/* 按钮区域 */
.btn-group {
  margin-top: 32px;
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

.login-link {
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

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

@keyframes slideUp {
  from { transform: translateY(100%); }
  to { transform: translateY(0); }
}
</style>