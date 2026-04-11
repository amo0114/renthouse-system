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

    <div class="login-shell">
      <section class="login-hero">
        <div class="login-hero__eyebrow">MOYUAN ADMIN</div>
        <div class="login-hero__brand">
          <el-icon :size="22" class="logo-icon">
            <HomeFilled />
          </el-icon>
          <span>MoYuan Console</span>
        </div>
        <h1>把房源、合同、账务和日常运营放进一个清晰的后台里。</h1>
        <p>
          为租房业务设计的管理控制台，重点突出待审核房源、异常账单、带看预约与操作留痕，
          让运营动作更少切换、更少丢失上下文。
        </p>

        <div class="hero-metrics">
          <div class="hero-metric">
            <span class="hero-metric__label">Focus</span>
            <strong class="hero-metric__value">审核</strong>
            <span class="hero-metric__hint">房源与异常处理优先</span>
          </div>
          <div class="hero-metric">
            <span class="hero-metric__label">Coverage</span>
            <strong class="hero-metric__value">合同</strong>
            <span class="hero-metric__hint">签署、履约、终止全链路</span>
          </div>
          <div class="hero-metric">
            <span class="hero-metric__label">Control</span>
            <strong class="hero-metric__value">日志</strong>
            <span class="hero-metric__hint">关键操作可追踪、可复盘</span>
          </div>
        </div>

        <ul class="login-highlights">
          <li>房源审核、上下架、发布人信息一屏联动。</li>
          <li>账单、报修、预约模块保持一致的数据结构与操作路径。</li>
          <li>适合平台运营视角的轻量决策面板，而不是堆砌式 BI 页面。</li>
        </ul>
      </section>

      <section class="login-panel">
        <div class="login-panel__header">
          <span class="login-panel__badge">管理员登录</span>
          <h2>进入管理后台</h2>
          <p>使用管理员账户登录，查看业务总览、处理待办和维护平台数据。</p>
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
              进入工作台
            </el-button>
          </el-form-item>
        </el-form>

        <div class="login-panel__footer">
          后台仅限平台管理员使用，所有关键操作都会记录日志。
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
  align-items: center;
  justify-content: center;
  position: relative;
  padding: 40px 24px;

  .header-tools {
    position: absolute;
    top: 24px;
    right: 24px;
  }
}

.login-shell {
  width: min(1120px, 100%);
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(360px, 420px);
  gap: 24px;
  position: relative;
  z-index: 1;
}

.login-hero,
.login-panel {
  border-radius: 28px;
  border: 1px solid var(--border-default);
  background: rgba(255, 255, 255, 0.78);
  backdrop-filter: blur(24px);
  box-shadow: 0 28px 60px rgba(15, 23, 42, 0.08);
}

.login-hero {
  padding: 40px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 620px;
  background:
    radial-gradient(circle at top right, rgba(0, 113, 227, 0.16), transparent 34%),
    linear-gradient(160deg, rgba(255, 255, 255, 0.92), rgba(247, 250, 255, 0.84));

  .logo-icon {
    color: var(--el-color-primary);
  }

  h1 {
    max-width: 11ch;
    margin: 18px 0 14px;
    font-size: clamp(36px, 4vw, 58px);
    line-height: 1.04;
    letter-spacing: -0.06em;
    color: var(--el-text-color-primary);
  }

  p {
    max-width: 560px;
    font-size: 16px;
    line-height: 1.7;
    color: var(--el-text-color-secondary);
  }
}

.login-hero__eyebrow {
  display: inline-flex;
  width: fit-content;
  padding: 8px 12px;
  border-radius: 999px;
  background: rgba(0, 113, 227, 0.08);
  color: var(--el-color-primary);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.login-hero__brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-top: 22px;
  font-size: 18px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.hero-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin: 32px 0 28px;
}

.hero-metric {
  padding: 18px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.78);
  border: 1px solid rgba(255, 255, 255, 0.72);
  box-shadow: 0 14px 30px rgba(15, 23, 42, 0.06);
}

.hero-metric__label {
  display: block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.18em;
  text-transform: uppercase;
  color: var(--el-text-color-secondary);
}

.hero-metric__value {
  display: block;
  margin: 10px 0 8px;
  font-size: 26px;
  line-height: 1;
  letter-spacing: -0.04em;
  color: var(--el-text-color-primary);
}

.hero-metric__hint {
  display: block;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}

.login-highlights {
  display: grid;
  gap: 12px;
  padding: 0;
  margin: 0;
  list-style: none;

  li {
    position: relative;
    padding-left: 18px;
    color: var(--el-text-color-primary);
    line-height: 1.7;

    &::before {
      content: '';
      position: absolute;
      top: 12px;
      left: 0;
      width: 8px;
      height: 8px;
      border-radius: 999px;
      background: linear-gradient(135deg, var(--el-color-primary), #67c23a);
    }
  }
}

.login-panel {
  padding: 32px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.login-panel__header {
  margin-bottom: 26px;

  h2 {
    margin: 18px 0 10px;
    font-size: 30px;
    line-height: 1.1;
    letter-spacing: -0.04em;
    color: var(--el-text-color-primary);
  }

  p {
    color: var(--el-text-color-secondary);
    line-height: 1.7;
  }
}

.login-panel__badge {
  display: inline-flex;
  align-items: center;
  padding: 7px 12px;
  border-radius: 999px;
  background: var(--surface-muted);
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.14em;
}

.login-form {
  .el-form-item {
    margin-bottom: 18px;

    &:last-child {
      margin-bottom: 0;
      margin-top: 28px;
    }
  }

  :deep(.el-form-item__label) {
    padding-bottom: 8px;
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  .el-input {
    :deep(.el-input__wrapper) {
      min-height: 48px;
      box-shadow: none;
      border: 1px solid var(--border-default);
      border-radius: 14px;
      background-color: rgba(255, 255, 255, 0.72);
      transition: all 0.2s;

      &:hover {
        border-color: rgba(0, 113, 227, 0.16);
      }

      &.is-focus {
        border-color: rgba(0, 113, 227, 0.24);
      }
    }

    :deep(.el-input__inner) {
      font-size: 15px;
    }
  }

  .login-button {
    width: 100%;
    height: 48px;
    font-size: 15px;
    font-weight: 600;
    border-radius: 14px;
    transition: all 0.2s;

    &:active {
      transform: scale(0.98);
    }
  }
}

.login-panel__footer {
  margin-top: 18px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--el-text-color-secondary);
}

html.dark {
  .login-hero,
  .login-panel {
    background: rgba(20, 21, 24, 0.82);
  }

  .login-hero {
    background:
      radial-gradient(circle at top right, rgba(10, 132, 255, 0.18), transparent 34%),
      linear-gradient(160deg, rgba(22, 22, 25, 0.95), rgba(14, 15, 18, 0.88));
  }

  .hero-metric,
  .login-form .el-input :deep(.el-input__wrapper) {
    background: rgba(255, 255, 255, 0.04);
  }
}

@media (max-width: 768px) {
  .login-container {
    .header-tools {
      top: 20px;
      right: 20px;
    }
  }

  .login-shell {
    grid-template-columns: 1fr;
  }

  .login-hero {
    min-height: auto;
    padding: 28px 24px;

    h1 {
      max-width: none;
      font-size: 34px;
    }
  }

  .hero-metrics {
    grid-template-columns: 1fr;
  }

  .login-panel {
    padding: 24px;
  }
}
</style>
