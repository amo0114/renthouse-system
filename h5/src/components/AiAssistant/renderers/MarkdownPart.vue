<template>
  <div class="md-content" v-html="part.html" @click="handleClick"></div>
</template>

<script setup>
import { useRouter } from 'vue-router'

defineProps({
  part: {
    type: Object,
    required: true
  }
})

const router = useRouter()

const handleClick = (e) => {
  const anchor = e.target.closest('a')
  if (!anchor) return
  const href = anchor.getAttribute('href')
  if (href && href.startsWith('/')) {
    e.preventDefault()
    router.push(href)
  }
}
</script>
