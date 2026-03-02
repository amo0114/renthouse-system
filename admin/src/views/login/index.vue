<template>
  <div class="login-container">
    <div class="header-tools">
      <el-switch
        v-model="isDark"
        inline-prompt
        :active-icon="Moon"
        :inactive-icon="Sunny"
        @change="toggleTheme"
      />
    </div>
    
    <div class="login-content">
      <div class="login-header">
        <el-icon :size="48" class="logo-icon">
          <HomeFilled />
        </el-icon>
        <h1>房屋租赁后台</h1>
      </div>

      <el-form 
        ref="loginFormRef" 
        :model="loginForm" 
        :rules="loginRules" 
        class="login-form"
      >
        <el-form-item prop="username">
          <el-input
            v-model="loginForm.username"
            placeholder="账户"
            size="large"
          />
        </el-form-item>
        
        <el-form-item prop="password">
          <el-input
            v-model="loginForm.password"
            type="password"
            placeholder="密码"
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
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

const toggleTheme = () => {
  const html = document.documentElement
  if (isDark.value) {
    html.classList.add('dark')
  } else {
    html.classList.remove('dark')
  }
  if (appStore?.toggleDark) {
    appStore.toggleDark()
  }
}

onMounted(() => {
  const savedTheme = localStorage.getItem('theme')
  isDark.value = savedTheme === 'dark'
  if (isDark.value) {
    document.documentElement.classList.add('dark')
  }
  
  if (clearAuth) clearAuth()
  if (userStore?.resetState) userStore.resetState()
})

const loginForm = reactive({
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
  align-items: center;
  justify-content: center;
  background-color: var(--el-bg-color);
  position: relative;

  .header-tools {
    position: absolute;
    top: 24px;
    right: 24px;
  }

  .login-content {
    width: 100%;
    max-width: 340px;
    padding: 0 20px;

    .login-header {
      text-align: center;
      margin-bottom: 48px;

      .logo-icon {
        color: var(--el-text-color-primary);
        margin-bottom: 16px;
      }

      h1 {
        font-size: 28px;
        font-weight: 600;
        color: var(--el-text-color-primary);
        margin: 0;
        letter-spacing: -0.5px;
      }
    }

    .login-form {
      .el-form-item {
        margin-bottom: 16px;

        &:last-child {
          margin-bottom: 0;
          margin-top: 24px;
        }
      }

      .el-input {
        :deep(.el-input__wrapper) {
          box-shadow: none;
          border: 1px solid var(--el-border-color);
          border-radius: 8px;
          background-color: var(--el-fill-color-blank);
          transition: all 0.2s;

          &:hover {
            border-color: var(--el-border-color-hover);
          }

          &.is-focus {
            border-color: var(--el-color-primary);
          }
        }

        :deep(.el-input__inner) {
          font-size: 15px;
        }
      }

      .login-button {
        width: 100%;
        height: 44px;
        font-size: 15px;
        font-weight: 500;
        border-radius: 8px;
        transition: all 0.2s;

        &:active {
          transform: scale(0.98);
        }
      }
    }
  }
}

@media (max-width: 768px) {
  .login-container {
    .header-tools {
      top: 20px;
      right: 20px;
    }

    .login-content {
      max-width: 100%;
      padding: 0 24px;
    }
  }
}
</style>