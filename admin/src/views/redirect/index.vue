<template>
  <div class="redirect-container" />
</template>

<script setup>
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()

onMounted(async () => {
  const targetPath = `/${route.params.pathMatch || ''}`.replace(/\/+/g, '/').replace(/\/$/, '') || '/'
  const query = { ...route.query }

  const targetView = {
    name: query.name,
    path: targetPath,
    fullPath: router.resolve({ path: targetPath, query }).fullPath
  }

  if (query.name) {
    appStore.delCachedView(targetView)
  }

  await router.replace({ path: targetPath, query })
})
</script>
