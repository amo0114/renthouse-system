<template>
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import { onMounted } from 'vue'
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import { useAppStore } from '@/stores/app'

const appStore = useAppStore()

onMounted(() => {
  // 暗黑模式会自动应用，无需额外处理
})
</script>
