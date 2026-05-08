<template>
  <div class="login-container">
    <div class="header-tools">
      <el-switch
        v-model="isDark"
        inline-prompt
        :active-icon="Moon"
        :inactive-icon="Sunny"
      />
    </div>

    <div class="login-split">
      <section class="login-brand">
        <div class="brand-decorations">
          <div class="decor-circle-1"></div>
          <div class="decor-circle-2"></div>
        </div>
        
        <div class="brand-content">
          <div class="brand-logo">
            <el-icon :size="32" class="logo-icon"><HomeFilled /></el-icon>
            <span class="logo-text">房屋租赁管理平台</span>
          </div>
          <h1>让房产运营更简单</h1>
          <p>
            统一管理房源、合同、账务和日常运营。为平台提供清晰的数据视图与快捷的操作链路，让业务管理更加严谨可控。
          </p>
        </div>
      </section>

      <section class="login-panel">
        <div class="login-form-wrapper">
          <div class="login-panel__header">
            <h2>欢迎登录</h2>
            <p>请使用管理员账户进入系统</p>
          </div>

          <el-form
            ref="loginFormRef"
            :model="loginForm"
            :rules="loginRules"
            class="login-form"
            label-position="top"
          >
            <el-form-item prop="username" label="账户">
              <el-input
                v-model="loginForm.username"
                placeholder="请输入管理员账户"
                size="large"
              />
            </el-form-item>

            <el-form-item prop="password" label="密码">
              <el-input
                v-model="loginForm.password"
                type="password"
                placeholder="请输入登录密码"
                size="large"
                show-password
                @keyup.enter="handleLogin"
              />
            </el-form-item>

            <el-form-item>
              <el-button
                type="primary"
                :loading="loading"
                class="login-button"
                size="large"
                @click="handleLogin"
              >
                登录
              </el-button>
            </el-form-item>
          </el-form>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { HomeFilled, Moon, Sunny } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { useAppStore } from '@/stores/app'
import { clearAuth } from '@/utils/auth'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const appStore = useAppStore()

const loginFormRef = ref()
const loading = ref(false)
const isDark = ref(false)

watch(isDark, (value) => {
  document.documentElement.classList.toggle('dark', value)
  localStorage.setItem('theme', value ? 'dark' : 'light')
  localStorage.setItem('vueuse-color-scheme', value ? 'dark' : 'light')

  if (appStore) {
    appStore.isDark = value
  }
})

onMounted(() => {
  const savedTheme = localStorage.getItem('theme')
  isDark.value = savedTheme === 'dark' || document.documentElement.classList.contains('dark')
  
  if (clearAuth) clearAuth()
  if (userStore?.resetState) userStore.resetState()
})

const loginForm = reactive({
  username: '',
  password: ''
})

const loginRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 20, message: '用户名长度为4-20个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为6-20个字符', trigger: 'blur' }
  ]
}

async function handleLogin() {
  if (!loginFormRef.value) return
  
  await loginFormRef.value.validate(async (valid) => {
    if (valid) {
      loading.value = true
      try {
        if (userStore?.loginAction) {
          await userStore.loginAction(loginForm)
        }
        ElMessage.success('登录成功')
        const redirect = route.query.redirect || '/'
        router.push(redirect)
      } catch (error) {
        ElMessage.error(error.message || '登录失败')
      } finally {
        loading.value = false
      }
    }
  })
}
</script>

<style lang="scss" scoped>
.login-container {
  min-height: 100vh;
  display: flex;
  position: relative;
  background-color: var(--el-bg-color);

  .header-tools {
    position: absolute;
    top: 24px;
    right: 24px;
    z-index: 10;
  }
}

.login-split {
  display: flex;
  width: 100%;
  min-height: 100vh;
}

.login-brand {
  flex: 1;
  background-color: var(--el-color-primary-light-9);
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 60px;
  position: relative;
  overflow: hidden;
  transition: background-color 0.3s;
}

.brand-decorations {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  overflow: hidden;
  z-index: 1;
  pointer-events: none;

  .decor-circle-1 {
    position: absolute;
    width: 600px;
    height: 600px;
    border-radius: 50%;
    background: linear-gradient(135deg, var(--el-color-primary-light-5), var(--el-color-primary-light-8));
    top: -200px;
    right: -100px;
    opacity: 0.4;
    transition: all 0.3s;
  }

  .decor-circle-2 {
    position: absolute;
    width: 400px;
    height: 400px;
    border-radius: 50%;
    background: linear-gradient(135deg, var(--el-color-primary-light-7), var(--el-color-primary-light-9));
    bottom: -100px;
    left: -150px;
    opacity: 0.6;
    transition: all 0.3s;
  }
}

.brand-content {
  position: relative;
  z-index: 2;
  max-width: 500px;
  margin: 0 auto;

  .brand-logo {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 40px;
    
    .logo-icon {
      color: var(--el-color-primary);
    }
    
    .logo-text {
      font-size: 26px;
      font-weight: 600;
      color: var(--el-text-color-primary);
      letter-spacing: 1px;
    }
  }

  h1 {
    font-size: 38px;
    font-weight: 600;
    line-height: 1.3;
    margin-bottom: 24px;
    color: var(--el-text-color-primary);
  }

  p {
    font-size: 16px;
    line-height: 1.8;
    color: var(--el-text-color-regular);
  }
}

.login-panel {
  width: 480px;
  background-color: var(--el-bg-color);
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  box-shadow: -10px 0 30px rgba(0, 0, 0, 0.03);
  z-index: 3;
  transition: background-color 0.3s;
}

.login-form-wrapper {
  width: 100%;
  max-width: 360px;
  padding: 0 32px;
}

.login-panel__header {
  margin-bottom: 40px;

  h2 {
    font-size: 28px;
    font-weight: 600;
    color: var(--el-text-color-primary);
    margin: 0 0 8px 0;
  }

  p {
    color: var(--el-text-color-secondary);
    font-size: 14px;
    margin: 0;
  }
}

.login-form {
  .el-form-item {
    margin-bottom: 24px;

    &:last-child {
      margin-top: 32px;
      margin-bottom: 0;
    }
  }

  :deep(.el-form-item__label) {
    padding-bottom: 8px;
    font-size: 14px;
    color: var(--el-text-color-regular);
  }

  .el-input {
    :deep(.el-input__wrapper) {
      box-shadow: 0 0 0 1px var(--el-border-color) inset;
      padding: 1px 11px;
      border-radius: 4px;
      background-color: var(--el-bg-color);
      transition: all 0.2s;

      &:hover {
        box-shadow: 0 0 0 1px var(--el-color-primary) inset;
      }
      &.is-focus {
        box-shadow: 0 0 0 1px var(--el-color-primary) inset;
      }
    }
  }

  .login-button {
    width: 100%;
    border-radius: 4px;
    font-size: 16px;
    height: 44px;
  }
}

html.dark {
  .login-brand {
    background-color: #141414;
    border-right: 1px solid var(--el-border-color-darker);
  }

  .brand-decorations {
    .decor-circle-1 {
      background: linear-gradient(135deg, rgba(255,255,255,0.03), rgba(255,255,255,0.01));
    }
    .decor-circle-2 {
      background: linear-gradient(135deg, rgba(255,255,255,0.04), transparent);
    }
  }
  
  .login-panel {
    background-color: #1d1e1f;
    box-shadow: -10px 0 30px rgba(0, 0, 0, 0.2);
  }
}

@media (max-width: 850px) {
  .login-brand {
    display: none;
  }

  .login-panel {
    width: 100%;
    box-shadow: none;
  }
}
</style>